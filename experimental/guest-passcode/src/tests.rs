use super::*;
use std::fs;
fn dir() -> tempfile::TempDir {
    let d = tempfile::tempdir().unwrap();
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        fs::set_permissions(d.path(), fs::Permissions::from_mode(0o700)).unwrap();
    }
    d
}
fn open(d: &tempfile::TempDir) -> Bag {
    Bag::open(&d.path().canonicalize().unwrap(), Secret::new([41; 32])).unwrap()
}
fn a() -> Pin {
    Pin::new(*b"024681")
}
fn b() -> Pin {
    Pin::new(*b"753190")
}
#[test]
fn restart_rewrap_and_lock() {
    let d = dir();
    let mut bag = open(&d);
    assert!(bag.unlock(a()).is_err());
    assert_eq!(bag.enroll(a(), b()), Err(Error::Invalid));
    assert_eq!(
        bag.enroll(Pin::new(*b"abcdef"), Pin::new(*b"abcdef")),
        Err(Error::Invalid)
    );
    bag.enroll(a(), a()).unwrap();
    assert!(bag.locked());
    assert_eq!(bag.enroll(b(), b()), Err(Error::AlreadyEnrolled));
    assert!(Bag::open(&d.path().canonicalize().unwrap(), Secret::new([41; 32])).is_err());
    bag.unlock(a()).unwrap();
    let key = bag.master.clone().unwrap();
    let bytes = fs::read(bag.path()).unwrap();
    assert!(!bytes.windows(32).any(|s| s == &key[..]));
    assert!(!bytes.windows(6).any(|s| s == &a()[..]));
    bag.lock();
    assert!(bag.locked());
    assert_eq!(bag.change(b(), b(), b()), Err(Error::Denied));
    bag.change(a(), b(), b()).unwrap();
    assert!(bag.locked());
    drop(bag);
    let mut bag = open(&d);
    assert!(bag.locked());
    assert_eq!(bag.unlock(a()), Err(Error::Denied));
    bag.unlock(b()).unwrap();
    assert!(bag.master.as_ref().is_some_and(|k| **k == *key));
    assert_eq!(bag.unlock(a()), Err(Error::Denied));
    assert!(bag.locked());
}
#[test]
fn restart_preserves_backoff() {
    let d = dir();
    let mut bag = open(&d);
    bag.enroll(a(), a()).unwrap();
    for _ in 0..5 {
        assert!(matches!(bag.authenticate(b(), 100), Err(Error::Denied)));
    }
    drop(bag);
    let bag = open(&d);
    assert!(matches!(bag.authenticate(a(), 101), Err(Error::Wait(29))));
    assert!(bag.authenticate(a(), 130).is_ok());
    assert_eq!(delay(u32::MAX), 3600);
}
#[test]
fn rejects_corruption_and_wrong_device() {
    let d = dir();
    let mut bag = open(&d);
    bag.enroll(a(), a()).unwrap();
    let p = bag.path();
    let orig = fs::read(&p).unwrap();
    drop(bag);
    let mut wrong = Bag::open(&d.path().canonicalize().unwrap(), Secret::new([40; 32])).unwrap();
    assert_eq!(wrong.unlock(a()), Err(Error::Integrity));
    drop(wrong);
    let mut bag = open(&d);
    for i in [0, 8, 24, 48, 80, 96, 100, 108] {
        let mut x = orig.clone();
        x[i] ^= 1;
        fs::write(&p, x).unwrap();
        assert_eq!(bag.unlock(a()), Err(Error::Integrity));
        assert!(bag.locked());
    }
    fs::write(&p, &orig[..5]).unwrap();
    assert_eq!(bag.unlock(a()), Err(Error::Integrity));
    assert_eq!(bag.enroll(b(), b()), Err(Error::AlreadyEnrolled));
}
#[cfg(unix)]
#[test]
fn refuses_symlinks_and_shared_dirs() {
    use std::os::unix::fs::{PermissionsExt, symlink};
    let d = dir();
    let mut bag = open(&d);
    let other = d.path().join("other");
    fs::write(&other, b"untouched").unwrap();
    symlink(&other, bag.path()).unwrap();
    assert!(bag.unlock(a()).is_err());
    assert!(bag.enroll(a(), a()).is_err());
    assert_eq!(fs::read(other).unwrap(), b"untouched");
    drop(bag);
    fs::set_permissions(d.path(), fs::Permissions::from_mode(0o755)).unwrap();
    assert!(Bag::open(&d.path().canonicalize().unwrap(), Secret::new([41; 32])).is_err());
}
#[test]
fn kernel_requests_have_explicit_framing_and_persist() {
    let d = dir();
    let path = d.path().canonicalize().unwrap();
    let run = |op: &[u8], data: &[u8]| {
        let msg = [&[41u8; 32][..], data].concat();
        request(&path, op, &msg[..])
    };
    assert_eq!(run(b"enroll", b"12345612345"), Err(Error::Invalid));
    assert_eq!(run(b"enroll", b"1234561234560"), Err(Error::Invalid));
    assert_eq!(run(b"enroll", b"123456123457"), Err(Error::Invalid));
    assert!(!path.join("oneios.bag").exists());
    run(b"enroll", b"123456123456").unwrap();
    assert_eq!(run(b"verify", b"123457"), Err(Error::Denied));
    run(b"verify", b"123456").unwrap();
    run(b"change", b"123456004321004321").unwrap();
    assert_eq!(run(b"verify", b"123456"), Err(Error::Denied));
    run(b"verify", b"004321").unwrap();
    assert_eq!(run(b"reset", b""), Err(Error::Invalid));
}
