# Contributing to Kudukka

Thanks for your interest in Kudukka 🫙 — a 100% offline savings-pot app.

## Ways to help

- 🐛 **Report bugs** — open an issue with your app version, Android version, and steps to reproduce.
- 💡 **Suggest features** — open an issue describing the idea and why it helps savers.
- 🌍 **Translations** — Kudukka currently speaks English and Malayalam. New languages are very welcome.
- 🔧 **Code** — fork, make your change, and open a pull request.

## Ground rules (the Kudukka promise)

These are non-negotiable, and PRs that break them won't be merged:

1. **100% offline** — no internet permission, no network calls, no analytics, no ads, no tracking.
2. **No account** — the app must work fully with no sign-up.
3. **Data stays on device** — nothing leaves the phone except what the user explicitly shares.
4. **Ticked is green** — in every theme, light and dark.
5. **Accessible** — TalkBack labels and reduced-motion support for new UI.

## Building

Android app in Kotlin (minSdk 24, targetSdk 35, package `com.kalam100.app`). Open in Android Studio or run `./gradlew assembleDebug`. Run tests with `./gradlew test`.

## License

By contributing, you agree your contribution is licensed under the MIT License (see [LICENSE](LICENSE)).
