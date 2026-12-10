# OneiOS access file

The owner distributes one signed `oneios-access.txt` file. A tester imports it once in the OneiOS manager. It works on any phone model that the manager supports; it is not tied to an individual request code. New testers do not need a new APK or a new access file.

## Tester

1. Install the OneiOS manager version with access-file support.
2. Allow root access and tap **Check again**.
3. Tap **Import access file** and choose the owner's `oneios-access.txt` file. The three-dot menu also has an import action.
4. Tap **Check again**. The access file stays in the app's private storage, so importing it again is unnecessary.

## Owner

The reusable access file is at `local-secrets/oneios-access.txt` in the local checkout. Share that file with trusted testers. Keep `local-secrets/oneios-approval.pk8` private and backed up; it is the signing key and is ignored by Git.

The access file is a bearer pass: **anyone who obtains a copy can import it on a supported phone**. Do not publish it in the public GitHub repository. To revoke a leaked file, the manager must be updated with a new public key and a new access file.
