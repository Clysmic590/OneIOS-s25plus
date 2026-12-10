# Tester approvals without rebuilding the manager

OneiOS manager verifies an Ed25519 approval file against the request code from the phone. The signing key is **not** in the APK. Each file works only for the phone whose code was signed. The owner needs to distribute an updated manager once to gain this feature; later approvals require only a new signed file.

## Tester

1. In OneiOS, tap **Check again**, then **Apply for tester access** and share the request code with the project owner. Do not send the serial number.
2. Save the `.txt` approval file the owner sends to the phone.
3. In the manager's three-dot menu, tap **Import tester approval** and choose that file. Then tap **Check again**. The app verifies the signature and checks that the code belongs to this phone.

## Project owner

Keep `local-secrets/oneios-approval.pk8` private and backed up. It was generated once for this manager version, is ignored by Git, and must never be uploaded or shared. Losing it means new approvals would require a new manager APK with a new public key.

From the `oneios-app-push2` directory, with Java 21 or newer:

```powershell
java tools/oneios-approval/ApprovalTool.java sign local-secrets/oneios-approval.pk8 REQUEST_CODE tester-approval.txt
```

Replace `REQUEST_CODE` with the exact 64-character code the tester shared. Send them `tester-approval.txt`, never the `.pk8` file. The signed file is bound to the code, so it cannot approve a different phone. The manager still enforces the supported-model checks.

Existing approvals embedded in earlier builds continue to work. Removing iOS files does not remove a tester's imported approval.
