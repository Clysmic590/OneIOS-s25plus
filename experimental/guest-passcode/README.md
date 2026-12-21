# OneiOS iKernel software keybag

This development interface tests persistence, enrollment, verification and PIN changes. It never starts a guest. Normal boot and sleep do not call it. Neither Settings nor SpringBoard can use it yet. It has no access to the Apple system keybag and protects no iOS files. Use synthetic test values only.

## Host contract

Run `ikernel --oneios-keybag <absolute private directory> <operation>` from a trusted supervisor. Provision a separate canonical directory with mode 0700 owned by the supervisor and no untrusted writers anywhere on the path. Pass one binary request via a private pipe to stdin and close the writer. Never pass secrets as arguments, environment variables or log messages.

Start each request with the same 32 random bytes from a trusted device secret provider outside the guest. The caller must implement this provider before deployment. Keep the secret separate from the record. Then append exactly the following six-digit ASCII fields without separators or newlines.

| Operation | Fields |
| --- | --- |
| enroll | New PIN twice |
| verify | Current PIN |
| change | Current PIN, then new PIN twice |

Exit codes are 0 for success, 1 for unavailable storage, integrity or internal errors, 2 for invalid input, 3 for denied, 4 for retry delay and 5 for already enrolled. Treat all errors as locked. Verification never creates a missing keybag. No operation returns key bytes.

The record stores an encrypted random master key. Changing the PIN preserves that key. The attempt counter and retry deadline persist across process restarts. A privileged host can restore old files, alter the clock or inspect process memory. There is no hardware rollback protection. Never interpret this test as proof that an iPhone passcode is configured.

## Tests

Run `cargo test --release --locked` in this directory. The S25 workflow also runs `check-arm64.sh` against the compiled Android iKernel under QEMU with public fixtures. These tests do not establish device or lock-screen compatibility.
