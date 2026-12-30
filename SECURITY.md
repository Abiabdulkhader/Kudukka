# Security Policy — Kudukka

Kudukka is a 100% offline Android app with no internet permission, no account, and no server. That removes most attack surface by design — but bugs can still exist, and we take reports seriously.

## Reporting a vulnerability

Please **do not** open a public issue for security problems. Instead:

1. Use GitHub's private vulnerability reporting on this repository (**Security → Report a vulnerability**), or
2. Contact the maintainer, Abi Abdulkhader, through GitHub.

Include: app version, Android version, what you found, and steps to reproduce.

## What to expect

- Acknowledgement as soon as possible (this is a one-person open-source project).
- A fix in the next release, with credit in the release notes if you'd like it.

## Verifying your download

Every release lists a SHA-256 checksum. Verify your APK matches before installing:

```
sha256sum Kudukka-vX.Y.Z.apk
```

Only download Kudukka from this repository's Releases page.
