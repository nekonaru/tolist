# Security policy

## Supported versions

Only the latest release of tolist receives security fixes.

## Reporting a vulnerability

Please report security issues privately, not in a public issue or pull request.

1. Open the repository's **Security** tab on GitHub.
2. Choose **Report a vulnerability** (GitHub private advisory).
3. Describe what you found, the steps to reproduce it, the affected version, and the impact you expect.

You will get an acknowledgement as soon as the report is read. Fixes are prepared privately and shipped in a patch release, and the advisory is published after the fix is available.

## What to expect

- A confirmation when the report is received.
- A private fix release for valid reports, with credit in the advisory unless you prefer to stay anonymous.
- Requests for more information if the report cannot be reproduced.

## Scope

tolist is an Android app with no backend and no internet permission. Relevant reports include local data exposure, bypasses of the PIN lock, unsafe handling of imported backup files or picked documents, exported component issues, and release or signing pipeline problems.

## What the PIN does and does not protect

The PIN is a display lock, not encryption. It keeps the app's content away from someone holding the unlocked phone, and while it is set the app also blocks screenshots and hides notification previews. It does not encrypt the database, and it does not protect the data from anything that can already read the app's private storage.

What protects the data at rest is the Android app sandbox: the database, preferences and attachments live in the app's private directory, which other apps cannot read on a normal, non-rooted device. That protection is only as strong as the device. It does not hold against a rooted device, a custom ROM, a compromised or debugged operating system, someone who knows the device unlock code (the forgot-PIN recovery accepts device credentials and then removes the app PIN), or a forensic extraction of an unlocked device.

Exported backups leave the sandbox. A plain ZIP export is unprotected and anyone who gets the file can read it. An encrypted .tlst export is only as strong as its passphrase (AES-256-GCM with a PBKDF2-HMAC-SHA256 key). Android backup is disabled for the app, so the OS does not copy its data on its own.

The optional calendar sync writes task titles, notes and times to the calendar you pick. If that calendar belongs to a synced account, the calendar app may upload them to that account's cloud.
