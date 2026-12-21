// SPDX-License-Identifier: GPL-3.0-or-later
#![forbid(unsafe_code)]
//! OneiOS software keybag. This is a separate format, never an Apple system bag.
//! The caller owns a private directory and supplies an independent random device
//! secret from outside the guest. The raw secret, PIN and master never go to disk.
use argon2::{Algorithm, Argon2, Params, Version};
use chacha20poly1305::{KeyInit, XChaCha20Poly1305, aead::AeadInPlace};
use hkdf::Hkdf;
use hmac::{Hmac, Mac};
use sha2::Sha256;
use std::{
    fs::{File, OpenOptions},
    io::{Read, Write},
    path::{Path, PathBuf},
    time::{SystemTime, UNIX_EPOCH},
};
use subtle::ConstantTimeEq;
use zeroize::Zeroizing;
pub type Pin = Zeroizing<[u8; 6]>;
pub type Secret = Zeroizing<[u8; 32]>;
#[derive(Debug, PartialEq, Eq)]
pub enum Error {
    Storage,
    AlreadyEnrolled,
    Invalid,
    Denied,
    Wait(u64),
    Unavailable,
    Integrity,
}
type Result<T> = std::result::Result<T, Error>;
impl From<std::io::Error> for Error {
    fn from(_: std::io::Error) -> Self {
        Error::Storage
    }
}

// Fixed, versioned record. Authenticate before reading any attempt metadata.
// magic | salt | nonce | encrypted key | tag | failures | retry time | HMAC
const MAGIC: &[u8; 8] = b"OIOSKB01";
const LEN: usize = 140;
type Record = [u8; LEN];
fn random<const N: usize>() -> Result<Zeroizing<[u8; N]>> {
    let mut b = Zeroizing::new([0; N]);
    getrandom::getrandom(&mut b[..]).map_err(|_| Error::Unavailable)?;
    Ok(b)
}
fn subkey(device: &Secret, domain: &[u8]) -> Result<Secret> {
    let mut key = Secret::default();
    Hkdf::<Sha256>::new(Some(MAGIC), &device[..])
        .expand(domain, &mut key[..])
        .map_err(|_| Error::Unavailable)?;
    Ok(key)
}
fn mac(device: &Secret, r: &Record) -> Result<Hmac<Sha256>> {
    let key = subkey(device, b"record")?;
    let mut mac =
        <Hmac<Sha256> as Mac>::new_from_slice(&key[..]).map_err(|_| Error::Unavailable)?;
    mac.update(&r[..108]);
    Ok(mac)
}
fn validate(pin: &Pin) -> Result<()> {
    if !pin.iter().all(u8::is_ascii_digit) {
        return Err(Error::Invalid);
    }
    Ok(())
}
fn confirm(pin: &Pin, again: &Pin) -> Result<()> {
    validate(pin)?;
    if !bool::from(pin[..].ct_eq(&again[..])) {
        return Err(Error::Invalid);
    }
    Ok(())
}
fn cipher(device: &Secret, pin: &Pin, salt: &[u8]) -> Result<XChaCha20Poly1305> {
    let pepper = subkey(device, b"pin")?;
    let mut key = Secret::default();
    let params = Params::new(19456, 2, 1, Some(32)).map_err(|_| Error::Unavailable)?;
    Argon2::new_with_secret(&pepper[..], Algorithm::Argon2id, Version::V0x13, params)
        .map_err(|_| Error::Unavailable)?
        .hash_password_into(&pin[..], salt, &mut key[..])
        .map_err(|_| Error::Unavailable)?;
    Ok(XChaCha20Poly1305::new((&*key).into()))
}
fn seal(device: &Secret, pin: &Pin, mut master: Secret) -> Result<Record> {
    let mut r = [0; LEN];
    r[..8].copy_from_slice(MAGIC);
    getrandom::getrandom(&mut r[8..48]).map_err(|_| Error::Unavailable)?;
    let c = cipher(device, pin, &r[8..24])?;
    let tag = c
        .encrypt_in_place_detached((&r[24..48]).into(), &r[..24], &mut master[..])
        .map_err(|_| Error::Unavailable)?;
    r[48..80].copy_from_slice(&master[..]);
    r[80..96].copy_from_slice(&tag);
    Ok(r)
}
fn delay(n: u32) -> u64 {
    if n < 5 {
        0
    } else {
        (30u64 << (n - 5).min(7)).min(3600)
    }
}
fn now() -> Result<u64> {
    Ok(SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_err(|_| Error::Unavailable)?
        .as_secs())
}

pub struct Bag {
    dir: PathBuf,
    device: Secret,
    _lease: File,
    master: Option<Secret>,
}
impl Bag {
    /// The caller must provision an exclusive private directory and stable device key.
    /// No implicit creation of a missing bag on verification, ever.
    pub fn open(dir: &Path, device: Secret) -> Result<Self> {
        if !dir.is_absolute() || !dir.symlink_metadata()?.is_dir() {
            return Err(Error::Storage);
        }
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            if dir.metadata()?.permissions().mode() & 0o077 != 0 || dir.canonicalize()? != dir {
                return Err(Error::Storage);
            }
        }
        let mut opt = OpenOptions::new();
        opt.read(true).write(true).create(true).truncate(false);
        #[cfg(unix)]
        {
            use std::os::unix::fs::OpenOptionsExt;
            opt.mode(0o600)
                .custom_flags(libc::O_NOFOLLOW | libc::O_NONBLOCK);
        }
        let lease = opt.open(dir.join("oneios.lock"))?;
        if !lease.metadata()?.is_file() {
            return Err(Error::Storage);
        }
        lease.try_lock().map_err(|_| Error::Storage)?;
        Ok(Self {
            dir: dir.to_owned(),
            device,
            _lease: lease,
            master: None,
        })
    }
    fn path(&self) -> PathBuf {
        self.dir.join("oneios.bag")
    }
    fn read(&self) -> Result<Record> {
        let mut opt = OpenOptions::new();
        opt.read(true);
        #[cfg(unix)]
        {
            use std::os::unix::fs::OpenOptionsExt;
            opt.custom_flags(libc::O_NOFOLLOW | libc::O_NONBLOCK);
        }
        let mut f = opt.open(self.path())?;
        let info = f.metadata()?;
        if !info.is_file() || info.len() != LEN as u64 {
            return Err(Error::Integrity);
        }
        #[cfg(unix)]
        {
            use std::os::unix::fs::MetadataExt;
            if info.nlink() != 1 || info.mode() & 0o077 != 0 {
                return Err(Error::Storage);
            }
        }
        let mut r = [0; LEN];
        f.read_exact(&mut r)?;
        mac(&self.device, &r)?
            .verify_slice(&r[108..])
            .map_err(|_| Error::Integrity)?;
        if &r[..8] != MAGIC {
            return Err(Error::Integrity);
        }
        Ok(r)
    }
    fn write(&self, mut r: Record, first: bool) -> Result<()> {
        let tag = mac(&self.device, &r)?.finalize().into_bytes();
        r[108..].copy_from_slice(&tag);
        let mut f = tempfile::NamedTempFile::new_in(&self.dir)?;
        f.write_all(&r)?;
        f.as_file().sync_all()?;
        if first {
            f.persist_noclobber(self.path())
                .map_err(|_| Error::Storage)?;
        } else {
            f.persist(self.path()).map_err(|_| Error::Storage)?;
        }
        #[cfg(unix)]
        File::open(&self.dir)?.sync_all()?;
        Ok(())
    }
    pub fn enroll(&mut self, pin: Pin, again: Pin) -> Result<()> {
        self.lock();
        match self.path().symlink_metadata() {
            Ok(_) => return Err(Error::AlreadyEnrolled),
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => (),
            Err(_) => return Err(Error::Storage),
        }
        confirm(&pin, &again)?;
        self.write(seal(&self.device, &pin, random()?)?, true)
    }
    fn authenticate(&self, pin: Pin, at: u64) -> Result<(Secret, Record)> {
        validate(&pin)?;
        let mut r = self.read()?;
        let until = u64::from_le_bytes(r[100..108].try_into().unwrap());
        if until > at {
            return Err(Error::Wait(until - at));
        }
        // A crash cannot erase an attempt. No key is released until the success commit.
        let n = u32::from_le_bytes(r[96..100].try_into().unwrap()).saturating_add(1);
        r[96..100].copy_from_slice(&n.to_le_bytes());
        r[100..108].copy_from_slice(&at.saturating_add(delay(n)).to_le_bytes());
        self.write(r, false)?;
        let mut key = Secret::default();
        key.copy_from_slice(&r[48..80]);
        let c = cipher(&self.device, &pin, &r[8..24])?;
        c.decrypt_in_place_detached(
            (&r[24..48]).into(),
            &r[..24],
            &mut key[..],
            (&r[80..96]).into(),
        )
        .map_err(|_| Error::Denied)?;
        r[96..108].fill(0);
        Ok((key, r))
    }
    pub fn unlock(&mut self, pin: Pin) -> Result<()> {
        self.lock();
        let (key, r) = self.authenticate(pin, now()?)?;
        self.write(r, false)?;
        self.master = Some(key);
        Ok(())
    }
    pub fn change(&mut self, old: Pin, new: Pin, again: Pin) -> Result<()> {
        self.lock();
        confirm(&new, &again)?;
        let (key, _) = self.authenticate(old, now()?)?;
        self.write(seal(&self.device, &new, key)?, false)
    }
    pub fn lock(&mut self) {
        self.master = None;
    }
    pub fn locked(&self) -> bool {
        self.master.is_none()
    }
}

/// One operation per iKernel process, from the trusted host only. The caller
/// must supply a stable, random 32-byte device secret, separate from the bag.
/// Read the entire request before mutating state. Never return unwrapped keys.
pub fn request(dir: &Path, operation: &[u8], mut input: impl Read) -> Result<()> {
    let count = match operation {
        b"verify" => 1,
        b"enroll" => 2,
        b"change" => 3,
        _ => return Err(Error::Invalid),
    };
    let mut device = Secret::default();
    input
        .read_exact(&mut device[..])
        .map_err(|_| Error::Invalid)?;
    if bool::from(device[..].ct_eq(&[0; 32])) {
        return Err(Error::Invalid);
    }
    let mut pins: [Pin; 3] = Default::default();
    for pin in &mut pins[..count] {
        input.read_exact(&mut pin[..]).map_err(|_| Error::Invalid)?;
        validate(pin)?;
    }
    if input.read(&mut Zeroizing::new([0u8; 1])[..])? != 0 {
        return Err(Error::Invalid);
    }
    let [first, second, third] = pins;
    let mut bag = Bag::open(dir, device)?;
    match operation {
        b"enroll" => bag.enroll(first, second),
        b"change" => bag.change(first, second, third),
        b"verify" => bag.unlock(first),
        _ => Err(Error::Invalid),
    }
}

#[cfg(test)]
mod tests;
