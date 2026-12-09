# OneiOS tester access

The manager allows only the supported Galaxy models **and** individually approved phones. The S24+ Exynos path remains experimental. A phone without approval can open the manager and request access, but cannot import an image or runtime or switch to iOS.

## Tester

1. Install the OneiOS manager APK and allow root access.
2. Tap **Apply for access** on the home screen.
3. Share the request code with the project owner. The request contains the model and a SHA-256 hash of the phone's hardware serial, not the serial itself.
4. After approval, install the updated APK and tap **Check again**.

## Project owner

1. Check that the request comes from someone you invited to test.
2. In the GitHub repository, set the Actions secret `ONEIOS_APPROVED_REQUEST_CODES` to the approved 64-character request codes, separated by newlines or commas. Keep existing codes when adding a tester; remove a code to revoke it in future builds.
3. Run **Build OneOS and OneiOS APKs** from the Actions tab. Its APK contains the approved hashes but no raw serials. Send the resulting OneiOS APK to the tester.

An empty or missing secret approves nobody. The build rejects malformed or duplicate codes. An older APK already installed on a phone does not learn about later revocations; testers must install the new APK for approval changes to take effect. This is a testing gate on rooted phones, not a way to prevent someone with root access from modifying their own copy of the app.
