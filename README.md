# Qarib

**A "want to visit" places app with Nextcloud sync and geofence notifications.**

Qarib (قريب — Arabic for "nearby") is a free, open-source Android app for saving places you want to visit and getting notified when you're close to one. No cloud account required to use it locally; optionally sync your places to Nextcloud via WebDAV.

Part of the [BARBURAS](https://barburas.com) open-source Android suite.

---

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01.png" width="180"/>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02.png" width="180"/>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03.png" width="180"/>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04.png" width="180"/>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05.png" width="180"/>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/06.png" width="180"/>
</p>

---

## Features

- **Save places** with name, category, photo, and a personal note
- **Search** via OpenStreetMap / Nominatim — no Google API key required
- **Map view** using osmdroid (OpenStreetMap tiles)
- **List view** sorted by country, with fast-scroll index
- **Geofence notifications** — get notified when you enter the radius of a saved place
- **Configurable radius** — 100 m, 250 m, 500 m, 1 km, 2 km, 5 km
- **Nextcloud sync** — places stored as JSON in your Nextcloud via WebDAV (Login Flow v2)
- **GPX import** — import saved places from a GPX file
- **Directions** — handed off to whichever maps app you prefer
- **Biometric app lock**
- **Dark and light theme**, in-app text size control
- **Privacy-first** — location processing is entirely on-device

---

## A note on place names and territories

Qarib does not decide how places, countries, or territories are named. It displays addresses and details as returned by the data source it queries (Nominatim / OpenStreetMap). Any naming of disputed or contested territories reflects that source, not a position taken by the app or its developer.

---

## Tech stack

- Kotlin + Jetpack Compose
- Material3
- Room (offline-first, local source of truth)
- Hilt
- OkHttp
- osmdroid (OpenStreetMap)
- Google GeofencingClient
- Nextcloud WebDAV + Login Flow v2

---

## Build

1. Clone the repo
2. Open in Android Studio
3. Build and run on a device or emulator running Android 9+

No API keys required.

---

## About Author

Hi, I'm [Andrei Barburas](https://barburas.com). By day, I work at the intersection of information management, intelligence gathering, and human cyber risk; designing systems that make sense of complexity and surface what usually stays unseen, drawing on a background in counter-terrorism research and the behavioral patterns behind radicalization and digital vulnerability. I also lecture in Ethics, Communication Management, and Cross-Cultural Management, and write and teach courses on psychology, culture, and critical thinking.

This corner of GitHub is the other side of that same instinct. I build a small collection of free, open-source tools for people who self-host: a suite of [Android Apps](https://github.com/stars/andreibarburas/lists/android-apps) designed around Nextcloud and selfhosters, along with [Home Assistant Apps](https://github.com/andreibarburas/hassio-apps) and a handful of [Wordpress Plugins](https://github.com/andreibarburas/lists/wordpress-plugins).

I started making these because I wanted something the existing options didn't offer; small, focused tools that fit my own self-hosted setup instead of forcing me to compromise. No ads, no tracking, GPLv3 licensed where applicable, and built to work with the tools people already run at home.

## AI Usage

I'm open about the fact that I use AI throughout development. It genuinely helps me move faster and build things I wouldn't otherwise have time for as one person. But AI doesn't replace the actual work; I still spend the evenings figuring out what something should actually do, testing it against real setups and edge cases, and tracking down the inevitable weird bugs. AI is a tool I use, not a shortcut around the thinking.

## Support

If my work saves you time, a small tip means a lot:

- **Donate:** [bunq.me/barburasdonations](https://bunq.me/barburasdonations?description=Donation%20from%20Github)
- **GitHub Sponsors:** [github.com/sponsors/andreibarburas](https://github.com/sponsors/andreibarburas)
- **Website:** [barburas.com](https://barburas.com)
- **Issues & feature requests:** [open an issue](https://github.com/andreibarburas/qarib-android/issues)

## Links

- [Play Store](https://play.google.com/store/apps/dev?id=6842866278906089090)
- [r/BarburasLab](https://reddit.com/r/barburaslab)
- [Privacy Policy](https://barburas.com/privacy-policy/)

## Other work on Github

- [Android Apps](https://github.com/stars/andreibarburas/lists/android-apps)
- [Home Assistant Apps](https://github.com/andreibarburas/hassio-apps)
- [Wordpress Plugins](https://github.com/stars/andreibarburas/lists/wordpress-plugins)

## License

All my work is licensed under the [GNU General Public License v3.0](LICENSE).

You are free to use, study, modify, and redistribute this software, provided that any distributed modifications are also licensed under GPL v3 and the source code remains available.

---

*by [andrei BARBURAS](https://barburas.com)*