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

The PIN lock is a privacy lock, not encryption. Data sits in the app's private storage, protected by the Android app sandbox.
