# NerfPrice — Android

[**English**](README.md) | [Русский](README.ru.md)

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Latest release](https://img.shields.io/github/v/release/SasayKudasay/nerfprice?label=release)
![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)

NerfPrice is an independent Android app (Kotlin + Jetpack Compose, Material 3) for free giveaways and discounts from **Epic Games Store, Steam, GOG, Prime Gaming, and Humble Bundle**. It shows prices for your region, converts them into a currency of your choice, and adds end-date countdowns, reminders, calendar integration, notifications, a home-screen widget, and in-app updates through GitHub Releases.

The interface is available in **English and Russian**; choose **System / English / Русский** in Settings. English is the default for every system language other than Russian.

Package: `dev.ars.egsfreebies` · App name: **NerfPrice** · Version: `1.8.0` (`versionCode 9`)

> Screenshots below show the Russian UI; a complete English UI is available in the app.

<p align="center">
  <img src="preview/screenshots/01-free-now.png" width="180" alt="Free giveaways available now">
  <img src="preview/screenshots/02-steam-discounts.png" width="180" alt="Steam discounts with search, filters and sorting">
  <img src="preview/screenshots/03-epic-discounts.png" width="180" alt="Epic Games discounts with end dates">
  <img src="preview/screenshots/04-prime-free.png" width="180" alt="Prime Gaming free games">
</p>
<p align="center">
  <img src="preview/screenshots/05-settings-region.png" width="180" alt="Region and currency settings">
  <img src="preview/screenshots/06-settings-notifications.png" width="180" alt="Notification settings">
  <img src="preview/screenshots/07-settings-appearance.png" width="180" alt="Appearance and update settings">
</p>
<p align="center">
  <img src="preview/verification/app-widget-light.png" width="330" alt="NerfPrice widget (light theme)">
  <img src="preview/verification/app-widget-dark.png" width="330" alt="NerfPrice widget (dark theme)">
</p>
<p align="center">
  <img src="preview/icon-main-squircle.png" width="140" alt="NerfPrice Graphite icon">
  <img src="preview/icon-accent-squircle.png" width="140" alt="NerfPrice Accent Arrow icon">
</p>

## Download

The ready-to-install APK is published on the **[Releases](../../releases/latest)** page:

- Release page: [`releases/latest`](../../releases/latest)
- Direct APK link: [`releases/latest/download/NerfPrice.apk`](../../releases/latest/download/NerfPrice.apk)

| | |
| --- | --- |
| File | `NerfPrice.apk` (release `v1.8.0`) |
| Size | 8,552,298 bytes (8.2 MB) |
| SHA-256 | `4973e39bc6c16ec7e7e99cadff7fd4e2ddcba7b2a29910542db6893a0cda5fdc` |
| Minimum Android | Android 8.0 (API 26) |
| Target Android | Android 15 (API 35) |
| Signature | Release key `NerfPrice` (RSA 4096, APK Signature Scheme v2, non-debuggable) |

The single asset name `NerfPrice.apk` is also used by the built-in updater. Release sizes and SHA-256 values refer to the build of December 30, 2026; after rebuilding locally, verify the new APK with `sha256sum NerfPrice.apk`.

### Installation

1. Download `NerfPrice.apk` from [Releases](../../releases/latest) or build it yourself (see [Build from source](#build-from-source)).
2. Open the file on your phone and allow installation from this source if Android asks. Play Protect may show the standard warning for apps distributed outside Google Play — choose **Install anyway** / **Install without verification**.
3. Updates over version 1.2.0 or newer are installed in place with the same signing key, keeping settings and data. If you still have the very first debug build (“Бесплатные игры”), uninstall it once because it was signed with a different key.
4. Or install over USB with debugging enabled:
   ```bash
   adb install -r NerfPrice.apk
   ```

No account, login, API key, or third-party store credentials are required: NerfPrice reads publicly available storefront pages and APIs.

## What's new in 1.8.0

- **Share giveaways and discounts**: long-press any giveaway or discount card in all five stores — in regular, compact, or calendar view — to open a share panel. Tap **Share** to send the title, store, price or discount, and link through Android's share sheet.
- **English and Russian sharing**: the share panel, share-sheet title, shared text, and error message follow the selected app language.
- Everything from 1.7.0 is included: full English and Russian localization, the language picker in Settings, deadlines and reminders, filters, calendar integration, five stores, the widget, and in-app updates via GitHub Releases.

## What's new in 1.7.0

- **Full English localization**: the interface, dates, prices, errors, notifications, calendar events, widget, and store requests are now available in English. Russian is preserved, and English is the default for all system locales except Russian.
- **Language picker in Settings**: a new **Language** section with **System**, **English**, and **Русский**. The choice is saved and applied immediately across the whole app — including notification channel names, price formatting (`en-US` or `ru-RU`), dates, the widget, and store data, which is reloaded in the selected language.
- **Localized store content**: Epic Games, Steam, GOG, Prime Gaming, and Humble Bundle now receive the selected language, so game titles and descriptions come back in that language; fallback store links follow the language too.
- Everything from 1.6.0 is included: **Show more** for discounts, load-order sorting, deadlines and reminders, filters, calendar integration, five stores, the widget, and in-app updates via GitHub Releases.

## Features

### Stores and sections

- **Epic Games**: **Free now** (active giveaways), **Upcoming** (announced future giveaways), **Calendar** (Epic Games and Prime Gaming future giveaways grouped by date), and **Discounts** (top 30 deals).
- **Steam**: **Free** (100% off) and **Discounts** (top 30 deals).
- **GOG**: **Free** (permanently free catalog games, not time-limited giveaways) and **Discounts** (top 30 deals).
- **Prime Gaming**: **Now** and **Upcoming** — games included with an Amazon Prime subscription (not available without one).
- **Humble Bundle**: **Discounts** (top 30 storefront deals).
- Each store has its own accent color, section counters, and cover art. Future giveaways can be added to the phone's calendar through the standard `ACTION_INSERT` intent without calendar permissions.
- **Deadlines**: active Epic Games and Prime Gaming giveaways and Epic Games / Steam discounts show their end date and a countdown when the store reports one. Deadlines turning red mean less than 2 hours remain. Deadlines and calendar buttons stay visible in compact mode.
- **Show more**: discount lists for Epic Games, Steam, and GOG start with 30 items and load the next page on demand for the current store; new items are appended to the end. Humble Bundle has no pagination because its storefront does not return further pages.
- **Sharing**: long-press any giveaway or discount card to open a share panel and send the offer through the Android share sheet.

### Region and currency

- **Region** controls the country used by Epic Games, Steam, and GOG. By default it is detected automatically by IP through `https://www.cloudflare.com/cdn-cgi/trace` (falling back to `US`). You can choose any of 30 countries manually or return to **Auto (by IP)**.
- **Humble Bundle** shows storefront prices (usually USD) and does not depend on the manual region; **Prime Gaming** is region-independent.
- **Display currency** is configured separately: **Auto (store currency)** keeps each store's native currency for the selected region, or pick one of 27 currencies: USD, EUR, GBP, RUB, UAH, KZT, UZS, TRY, PLN, CZK, CHF, NOK, SEK, DKK, HUF, RON, BRL, MXN, CAD, AUD, NZD, JPY, KRW, CNY, INR, SGD, HKD.
- **Currency conversion** uses `https://open.er-api.com/v6/latest/USD`. Rates are cached for 12 hours; when offline, the last cached rates are used. If a rate is missing, prices stay in store currencies and a notice appears in the header.
- Store-currency prices are shown as-is; converted prices are prefixed with `≈`. The mark is omitted when the store currency matches the selected currency. Formatting follows the selected language: Russian `ru-RU` (`12,34 $`, `1 234,56 ₽`) or English `en-US` (`$12.34`, `$1,234.56`). JPY, KRW, HUF, UZS, VND, IDR, CLP, and ISK are displayed without decimals; Epic Games API amounts for those currencies are handled accordingly.
- GOG receives the region currency from its catalog (`gogCurrencyCode`); unknown auto-detected regions omit the currency parameter and GOG returns USD; Hong Kong returns USD for GOG.

### Search, filters, and sorting

- Discount lists include **Search by title** with a clear button, **50%+ off**, **Ending soon** (ending within 48 hours), and sorting by **Discount**, **Price**, **Title**, **Deadline**, plus **Load order** (default). The active sort option is highlighted.
- The deadline filter and sort are shown only where offers with a known end date exist; offers without a deadline go last when sorting by deadline.
- Search works within the loaded list (top 30 or loaded pages), not across the entire store catalog.

### Notifications and reminders

- Two independent switches: **Free giveaways** (Epic Games, Steam, GOG, Prime Gaming) and **Discounts** (top 30 from Epic, Steam, GOG, Humble Bundle), each with per-store toggles: Epic Games, Steam, GOG, Prime Gaming, Humble Bundle.
- Notifications are sent **only for new items**: enabling a category (or installing the app) records the current items as a baseline without notifying; new giveaways, discounts, and upcoming → active transitions are reported once. State is tracked for all stores even when their notifications are off, so enabling a store does not report old items.
- **Background checks** use WorkManager with a network constraint: every **1 / 3 / 6 hours** (default 3 h). Android may delay background work to save battery.
- **Ending-soon reminders**: **24 hours** and **2 hours** before an active Epic Games or Prime Gaming giveaway or Epic Games / Steam discount ends, when notifications for that section and store are enabled. If the 24-hour moment has already passed, one reminder is sent; sending the 2-hour reminder marks the 24-hour one as handled. Each deadline is reminded at most once, and the next reminder is scheduled automatically. Keys from versions up to 1.4.0 are recognized so upgrading does not send duplicate reminders.
- **Quiet hours** (default 23:00–08:00, start and end configurable): background checks and reminders are postponed until quiet hours end if the offer has not expired. **Check now** runs immediately and ignores quiet hours.
- **Android channels**: Free giveaways, Discounts, Giveaways ending (high priority), Discounts ending (high priority). On Android 13+ notification permission is requested when notifications are enabled; if denied, a warning with a button to system settings is shown. Tapping a notification opens the app.
- Turning both category switches off cancels periodic work, reminders, and deferred checks.

### Appearance

- **Theme**: System (default), Light, or Dark, with Material 3 palettes and per-store accent colors.
- **App icon**: **Graphite** (default) or **Accent Arrow**, switched instantly in Settings without restarting. Both are adaptive icons (Android 8+) with a monochrome layer for themed icons on Android 13+, plus legacy and round bitmap variants.
- **Compact list**: denser giveaway and discount cards fit more items on screen.

### Home-screen widget

- **4×2 widget** (resizable, minimum height 110 dp): shows up to four active giveaways, or the nearest upcoming ones if nothing is active. The header shows the region and currency (or “Refreshing data…”), and the footer shows the last update time.
- **↻** triggers a background refresh (`WidgetRefreshWorker`) and updates the widget; **Open** and tapping a row open the app.
- The widget updates automatically when app data refreshes and follows the system light/dark theme (content follows the selected app language).

### Language and reliability

- **Language**: choose **System**, **English**, or **Русский** in Settings. The selection is stored and applied to the interface, dates, prices, notifications, widget, and store requests. For system languages other than Russian, English is used.
- **Covers** load over HTTPS and are cached in memory. Epic uses resized CDN covers (`resize=1&w=…`); Steam uses `header.jpg` 460×215 with a capsule fallback; GOG uses `coverHorizontal`/`coverVertical`; Prime and Humble use images from their responses.
- **Refreshing data**: the header refresh button reloads everything. Returning to the app refreshes automatically when data is older than 5 minutes; a local snapshot is kept for the widget and offline display.
- **Failure handling**: sections load in parallel and independently. If the network drops during a refresh, previously loaded data stays on screen with an error banner and a **Retry** button. If the network is unavailable on first launch, an error screen with **Retry** is shown. A failure in one store does not affect the others.

### Links, calendar, and in-app updates

- **Epic Games, GOG, Prime Gaming, Humble Bundle** open the game or offer page in the browser (or the store app if it handles the link).
- **Steam** first tries `steam://store/<appid>` in the official Steam Android app (`com.valvesoftware.android.steam.community`); if unavailable, it opens `https://store.steampowered.com/app/<appid>/` in the browser.
- **Calendar** uses the system `ACTION_INSERT` dialog with title, start/end time, description, and link. Future giveaways add a start event; active giveaways and discounts with a known deadline add an ending reminder 30 minutes before the end (or starting now if less than 30 minutes remain).
- **In-app updates** check `https://api.github.com/repos/SasayKudasay/nerfprice/releases/latest`, compare the version numerically, and download the APK over HTTPS into `filesDir/updates/`. Size and SHA-256 (taken from the release notes) are verified before installation through `FileProvider` and the system installer. The update banner and **What's new** dialog show version, file size, release notes, SHA-256, and a **View on GitHub** button. After installation, settings and data are preserved.

## Data sources

| Section | Request |
| --- | --- |
| Region | `GET https://www.cloudflare.com/cdn-cgi/trace` → `loc=…` line (e.g. `UZ`), cached for the process; fallback `US` |
| Exchange rates | `GET https://open.er-api.com/v6/latest/USD` (USD base), cached in `SharedPreferences` for 12 hours; stale cache used on failure |
| Epic giveaways | `https://store-site-backend-static.ak.epicgames.com/freeGamesPromotions?locale=<ru-RU/en-US>&country=<region>&allowCountries=<region>` |
| Epic discounts | `POST https://store.epicgames.com/graphql` — `Catalog.searchStore` (`onSale: true`, `country`, `locale: <ru-RU/en-US>`, `category: games/edition/base`, up to 40 items → top 30 by discount); end date from `promotions.promotionalOffers` when the active offer matches the discount percentage |
| Steam | `https://store.steampowered.com/search/results/?query=&infinite=1&cc=<region>&l=<russian/english>&category1=998&specials=1` (+ `maxprice=free` for freebies); deadlines from `GET https://store.steampowered.com/api/featuredcategories?cc=<region>&l=<russian/english>` → `specials.items[].discount_expiration` (up to 10 items, 2-minute cache, failures do not break the list) |
| GOG | `GET https://catalog.gog.com/v1/catalog` (`countryCode`, `locale=<ru-RU/en-US>`, `currencyCode`, `productType=in:game`; discounts: `order=desc:discount`, `limit=48` → top 30; free: `price=between:0,0`, up to 60 candidates → up to 20 games) |
| Prime Gaming | `GET https://luna.amazon.com/claims/home?g=s` (anonymous session cookies and CSRF token) + `POST https://luna.amazon.com/graphql` — `FREE_GAMES` and `EXPIRING` collections |
| Humble Bundle | `GET https://www.humblebundle.com/store/search?sort=discount&page=1&hmb_source=store` — HTML storefront cards (Next.js), up to 30 offers |
| App updates | `GET https://api.github.com/repos/SasayKudasay/nerfprice/releases/latest` (`Accept: application/vnd.github+json`, `User-Agent: NerfPrice-Android`); APK from `browser_download_url` (`NerfPrice.apk`), SHA-256 parsed from the release description |

Requests are retried once on failure; timeouts are 15 s connect, 25 s read, 30 s total (4–5 s for region detection). The updater uses a separate client without a total call timeout (15 s connect, 60 s read) so an ~8 MB download is not cut off. Only publicly accessible storefront pages and APIs are used, without authorization or API keys.

## Build from source

Requirements: JDK 17, Android SDK with platform `android-35` and `build-tools` 35.0.0, and internet access for Gradle dependencies.

```bash
git clone https://github.com/SasayKudasay/nerfprice.git
cd nerfprice
./build.sh
```

`build.sh` runs `assembleRelease` (via `./gradlew`, or a local toolchain at `~/opencode-android/.toolchain` when present) and copies the result to the project root:

- with `keystore.properties` — signed `NerfPrice-<version>.apk` (currently `NerfPrice-1.8.0.apk`);
- without it — unsigned `NerfPrice-<version>-unsigned.apk` (`NerfPrice-1.8.0-unsigned.apk`), which you can sign with your own key using `apksigner`.

Override paths with `ANDROID_TOOLCHAIN`, `JAVA_HOME`, `ANDROID_HOME`, or `GRADLE_BIN`; `local.properties` with `sdk.dir` is created automatically. Without `build.sh`, run `./gradlew assembleRelease`.

### Release signing

Release APKs are signed with a separate key that is not stored in the repository:

- Certificate: `CN=NerfPrice, OU=Personal, O=NerfPrice, L=Tashkent, ST=Tashkent, C=UZ` (RSA 4096, APK Signature Scheme v2, non-debuggable)
- Certificate SHA-256: `919e88b9a3311aff38fa115e03ebf6824a11d5331148b17a78e165c637b34ce0`
- `keystore.properties` and `keystore/` are listed in `.gitignore`; `signingConfigs.release` in `app/build.gradle.kts` is enabled only when `keystore.properties` exists.

For your own builds, create a keystore (`keytool -genkeypair ...`), keep it outside the repository, and point `keystore.properties` to it:

```properties
storeFile=keystore/your-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Only APKs signed with the same key can update an installed copy.

### Project layout

```
app/src/main/java/dev/ars/egsfreebies/
├── MainActivity.kt              # Activity, edge-to-edge, theme, ViewModel
├── NerfPriceApp.kt, Loc.kt      # Application context, localized strings/plurals, selected language helpers
├── data/                        # Stores (Epic, Steam, GOG, Prime, Humble), regions, currencies, prices, dates, settings, cache
├── notifications/               # Deadlines (24 h / 2 h), scheduler, worker, notification channels
├── widget/                      # 4×2 home-screen widget and refresh worker
├── update/                      # GitHub Releases API, release-notes parser, downloader, installer
└── ui/                          # Compose screens, cards, settings, theme, images, link opener, calendar, sharing, launcher icons
app/src/main/res/
├── values/strings.xml           # English (default) strings and plurals
├── values-ru/strings.xml        # Russian strings and plurals
├── xml/locales_config.xml       # Per-app language declaration (en, ru)
└── layout/, drawable/, xml/     # Widget, icons, update paths, themes
```

`AndroidManifest.xml` declares `android.permission.REQUEST_INSTALL_PACKAGES` for updates and a non-exported `androidx.core.content.FileProvider` with authority `${applicationId}.updates` and path `files-path updates/`.

The `preview/` folder contains UI screenshots, the widget preview, and icon previews. Local `keystore/`, `keystore.properties`, and built `NerfPrice*.apk` files are ignored by git.

## Limitations

- **Steam freebies** may be empty when Steam is not currently returning 100%-off games in search; this depends on the store.
- **Prime Gaming** games require an Amazon Prime subscription; the app shows the public storefront without signing in and does not claim games into your library.
- **GOG Free** lists permanently free catalog games, not time-limited giveaways; the list can change as the catalog updates.
- **Humble Bundle** prices are usually in USD and do not depend on the manual region; the selected currency is applied by conversion (with `≈`).
- **Currency rates** come from `open.er-api.com` and are cached for 12 hours; without a rate, prices stay in store currencies with a header warning.
- **Background checks** use WorkManager at the selected interval (1/3/6 h) when online; Android may defer them to save battery. Deadline reminders exist for time-limited Epic Games and Prime Gaming giveaways and Epic Games / Steam discounts where the store reports an end date; other offers and GOG/Humble Bundle have no deadline in the APIs used. Countdown text refreshes on screen redraw, not on a one-second tick.
- **Widget** shows up to 4 giveaways; if it is shorter than 2 cells, some rows may be clipped. Before the first data load it asks you to open the app.
- **Third-party public APIs** (GOG, Prime Gaming, Humble Bundle) can change their format without notice; an error in one store is shown only in that store's section and does not affect the others.
- **In-app updates** require internet and a published GitHub release with an asset named `NerfPrice-<version>.apk` or `NerfPrice.apk` (current releases publish `NerfPrice.apk`). Installation goes through the system installer with user confirmation and requires allowing installs from this source. SHA-256 is verified when present in the release description; otherwise only the file size is checked. Anonymous GitHub API limits are 60 requests per hour per IP.
- **Play Protect** may show the standard warning for APKs distributed outside Google Play, even for signed release builds.

## License

Source code is released under the [MIT](LICENSE) license.

## Disclaimer

NerfPrice is an unofficial client and is not affiliated with Epic Games, Inc., Valve Corporation, CD PROJEKT S.A. (GOG), Amazon.com, Inc. (Prime Gaming), or Humble Bundle, Inc. Epic Games, Epic Games Store, Steam, GOG, Prime Gaming, Humble Bundle, and related names and logos are trademarks of their respective owners. The app uses publicly available storefront pages and APIs; prices, discounts, and game availability may change at any time, and data accuracy is not guaranteed.
