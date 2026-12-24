## What's different in this fork

This is a fork of [DHIRAJ-J-S/MinimalSF_Launcher](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher). All credit for the original launcher goes to that project.

- **Three-mode search bar:** a mode icon next to the search bar switches between app search, web search (opens Samsung Internet, or the default browser if Samsung Internet is not installed) and Gemini (sends the query to Gemini). Single-match auto-launch stays in app mode.
- **Easy calling:** type `.` followed by a name to search your contacts. A space the keyboard adds after the `.` is ignored, and matching is Turkish-aware. Each result has inline **Ara** (call), **Mesaj** (SMS) and **WP** (WhatsApp) buttons. A lone `.` shows the last 15 calls, marked as incoming, outgoing, missed or rejected; private numbers are hidden. Contacts and call-log access are asked for at runtime, the first time you use the `.` search. The list is refreshed when the launcher comes back to the front, shown as soon as it finishes loading, and retried once if the call log is temporarily unavailable, so the first `.` shows the latest calls.
- **Hideable to-do list:** tap the "todo" header (chevron) to collapse or expand the to-do list. The collapsed state is remembered, and the list starts collapsed so the home screen has more room.
- **Map search:** type `?map` followed by a place, e.g. `?map kadıköy`. One row, "Haritada ara: kadıköy", appears; tap it or press Enter to open a Google Maps search. A space the keyboard adds after `?` is ignored.
- **Translation with DeepL (translate build only):** type `?tr` to enter a sticky translation mode right away. The mode button shows a translate icon and the field shows the hint "Çevrilecek metni yaz". Everything you type after that is translated with the DeepL API, which needs an internet connection. DeepL picks the direction between the two languages in your pair. By default the pair is your system language and English; if your system language is English, you are asked once which language to use. Names and quoted words are kept as they are, common abbreviations and slang are expanded, and a missing final period is added before translating. The result line shows the languages and "deepl"; tap it to copy the translation. The clear button clears the text and stays in the mode. On an empty field, the clear button, backspace, the mode button or Back leaves the mode.
  - Each user enters their own DeepL API key in Settings → search & keyboard → **DeepL API key**. No key is bundled with the app; the key is stored only on the device and is sent only to DeepL. Without a key, `?tr` shows a hint to enter one. Settings → search & keyboard → **Çeviri dilleri** changes both languages.
- **Phone info (`?sys`):** type `?sys` in app search to see the phone model and processor with core count, storage and RAM used / total with free space, the Android version with uptime, and the live network speed. The list refreshes once a second while it is shown. It only reads system info and needs no new permissions. The rows use the same compact style as a `?tr` result.
- **Calculator (`=`):** in app search, type `=` followed by a calculation, e.g. `=25*8`, and the result appears as you type. Tap it or press Enter to copy it. It knows `+ - * / ^`, brackets, `x` and `:`, and percentages written either way (`200+%10` and `200+10%` are both 220). Numbers follow the phone's language: in Turkish, `1.500` is one thousand five hundred and `1,5` is one and a half. It works offline and needs no permissions.
- **Calendar from the date:** tap the date on the home screen to open the default calendar app.
- **Hide app shortcuts from search:** long-press a shortcut in search and choose "aramadan kaldır". Hidden shortcuts can be brought back in Settings → "gizlenen kısayollar".
- **Links in web mode:** in web mode, a typed link (`https://…` or a domain such as `example.com`) opens directly instead of being searched. The search field uses a URL keyboard in web mode, so the keyboard does not add a space after "." and break links. Pressing Enter with an empty field in web mode opens the default browser app.

### Which APK to download

Both builds share the same application ID, so install one or the other.

The current release is [v1.3.4-fork.3](https://github.com/reis622/MinimalSF_Launcher/releases/tag/v1.3.4-fork.3) (fork v27). It attaches the lite build:

| Build | File | Translation (`?tr`) | Internet permission |
|---|---|---|---|
| Lite | `MinimalSF-fork-v27-lite.apk` | No | No |

Get it from the [fork releases](https://github.com/reis622/MinimalSF_Launcher/releases).

---


<h1><img src="assets/MSF_icon.png" width="50" align="absmiddle" alt="icon">&nbsp;MinimalSF</h1>

**Super Fast. Minimal. Monochrome. Under 1 MB.**

A lightweight, black & white Android home launcher built purely for speed. Type to search, auto-launch apps instantly. No bloat, no ads, no tracking, no network calls.

🌐 **Website:** [dhiraj-j-s.github.io/MinimalSF_Launcher](https://dhiraj-j-s.github.io/MinimalSF_Launcher/), try the type-to-launch demo right in your browser.

https://github.com/user-attachments/assets/63c2fac5-67a9-4997-858d-60da1021822d

<a href="https://github.com/DHIRAJ-J-S/MinimalSF_Launcher/releases/latest"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="54"></a>
<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/DHIRAJ-J-S/MinimalSF_Launcher"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54"></a>
<a href="https://f-droid.org/packages/io.github.dhiraj_j_s.minimalsf/"><img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="54"></a>

[![Latest release](https://img.shields.io/github/v/release/DHIRAJ-J-S/MinimalSF_Launcher?label=release)](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher/releases/latest)
[![F-Droid](https://img.shields.io/f-droid/v/io.github.dhiraj_j_s.minimalsf?label=F-Droid)](https://f-droid.org/packages/io.github.dhiraj_j_s.minimalsf/)
[![Downloads](https://img.shields.io/github/downloads/DHIRAJ-J-S/MinimalSF_Launcher/total?label=downloads)](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
[![VirusTotal: v1.3.4, 0 detections](https://img.shields.io/badge/VirusTotal-v1.3.4%20%C2%B7%200%20detections-brightgreen?logo=virustotal&logoColor=white)](https://www.virustotal.com/gui/file/5b6eedec32be2d344e61ec73a7e75c87b429ae214d95aaf14c9a5caa84d8a905/detection)

⭐ **Like MinimalSF? Star the repo** - it helps more people find it.

🧩 **Need more features?** Get the optional [MinimalSF Extended](https://github.com/DHIRAJ-J-S/MinimalSF_Extended) plugin.

---

## Features

### ⌨️ Type-to-Launch
- Keyboard ready as soon as you're home - start typing immediately
- Real-time filtering as you type
- Single match auto-launches after configurable delay
- Press enter / go on the keyboard to open the top result
- Results are numbered: type the number after your search to open that app, e.g. `w2` opens the 2nd result for `w`
- Results ranked: name prefix → keyword → word start → anywhere
- Matched letters highlighted in white
- Custom keywords per app (long press → set keyword), e.g. `wa` → WhatsApp
- Optional: an app's keyword replaces its name in search (settings → search & keyboard, off by default)
- Search bar position configurable: top or bottom of screen

### 🚀 Auto-Launch
- When only one app matches your search, it opens automatically
- Adjustable delay (Default: 100ms)

### 📱 All Apps
- Tap "all apps" to browse every installed app, as a list, a list of names only (no icons), or a grid of 2-7 columns
- Optional A-Z strip on the right: touch or drag a letter to jump there (settings, off by default)
- Work profile and dual apps are included, labelled `· work` and `· dual`
- Long press any app for its shortcuts, package name, version, app info, uninstall, keyword, or hide from search (plus **extended…** with the plugin below)
- Hidden apps stay in all apps, dimmed

### 🎵 Now Playing Music Bar
- Bar showing currently playing song and artist
- Works with any music app (YT Music, Spotify, Apple Music, etc.)
- Tap to play/pause
- Swipe left for next track, right for previous
- Long press to open the music player

### ☐ Inline Todo Checklist
- At the bottom of the home screen
- Add tasks, mark as done, mark as important (red), or remove
- Tap the `!` button to toggle important
- Removed a task by mistake? Tap "undo" within a few seconds
- Long press a task to read all of it and edit it

### 🕐 Clock
- Large bold clock on home screen
- Tap to open the system clock/alarms app
- 12-hour AM/PM by default, switchable to 24-hour

### 👆 Gestures
- Settings → Gestures: double tap, long press, swipe left / right / up / down on empty home space
- Defaults: double tap → lock screen, swipe down → notifications
- Actions: open an app, call a contact, app shortcut (e.g. WhatsApp "new chat"), specific app screen (Activity Launcher style), flashlight, camera & more
- Pick an app for a gesture by typing part of its name
- "Add to home screen" shortcuts from other apps (Chrome, Activity Launcher, etc.) are saved and can be assigned to gestures
- Long-press an app to see its shortcuts at the top of the menu

### ⏱️ Screen Time
- Today's screen time under the date, e.g. `screen time 2h 14m`
- Tap for today's top apps; opens Digital Wellbeing if the phone has it
- Long press an app to see its time today
- Needs "usage access" (Settings → Usage access). Read on-device only; totals can differ from Digital Wellbeing by a few minutes

### ✨ Make Your Home Screen Yours
- Hide the clock, date, screen time, now playing bar or todo list
- Optional RAM use in the top corner, e.g. `ram 3988/5388mb` (off by default)
- Bottom buttons as icon + text, icon only or text only, or hide them
- With the settings button hidden, "MinimalSF settings" appears in all apps and search

### 🎨 Custom UI
- Every dialog, prompt, menu, and picker uses a custom-built monochrome UI system
- Black background, thin grey borders, monospace font throughout

---

## ⚙️ Settings

| Menu | Options |
|---|---|
| 🏠 Default launcher | Shows ✓ when set; opens Android's home app settings |
| ⌨️ Search & keyboard | Auto-launch delay (0–600ms), matching (starts with / contains), keyword replaces app name, open keyboard on home, floating keyboard side (landscape) |
| 🖥️ Home screen | Show clock / date / RAM / screen time / now playing bar / todo, clock format and size, search bar position, bottom buttons and their style |
| 📱 All apps view | List, list without icons, or grid with 2–7 columns |
| 🔠 A-Z scrubber | Letter strip on the right of all apps (off by default) |
| 🔤 Font | Monospace / clean / phone default / Google Fonts / import .ttf/.otf, bold, and size |
| 👆 Gestures | Double tap, long press and four swipes, each with its own action |
| 🧩 Extended menu | With the MinimalSF Extended plugin: long press menu entries, coloured icons, hidden search bar, auto-launch on/off (otherwise "want more features?") |

---

## 🆕 What's new in 1.3.4

- **Light theme:** dark (default), light, or follow the phone, in settings → look ([#14](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher/issues/14))
- **Built in, no plugin needed:** coloured app icons, hiding the empty search bar and auto-launch on / off, plus a **long press menu** page to pick what it shows
- **Tidier settings:** look, home screen, search & keyboard and all apps pages
- **am / pm** in lower or upper case, a **Digital Wellbeing** button in the screen time list, and the home tip can be closed
- Ready for translations

See [CHANGELOG.md](CHANGELOG.md) for the full list.


---

## 🔐 Permissions

| Permission | Why |
|---|---|
| `<queries>` for launcher apps | List apps that have a launcher icon (no `QUERY_ALL_PACKAGES` needed) |
| `EXPAND_STATUS_BAR` | Pull down notification panel from home screen |
| `REQUEST_DELETE_PACKAGES` | Uninstall apps from long-press menu |
| `SET_ALARM` | Tap the clock to open alarms |
| `PACKAGE_USAGE_STATS` | Screen time (optional, user-granted "usage access") |
| `CALL_PHONE` | "Call contact" gesture calls directly (optional; without it the dialer opens) |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Read currently playing music info (optional, user-enabled) |
| `BIND_ACCESSIBILITY_SERVICE` | Lock the screen with a gesture (optional, user-enabled) |

---

## 🛡️ Privacy

- 🚫 **Zero network (lite build)** - the lite build of this fork has no internet permission. Optional font downloads are fetched by Google Play services, not by the app
- 🌐 **Translate build** - has the internet permission to send `?tr` text to the DeepL API with your own DeepL API key (entered in settings; no key is bundled)
- 🚫 **Zero tracking** - no analytics, no telemetry, no data collection
- 🚫 **Zero ads** - completely ad-free, forever
- 🚫 **Zero location** - no GPS or location access
- 💾 All data stored locally on device in SharedPreferences
- 🔓 Full source code available for audit
- 🧪 Release APKs scanned on [VirusTotal](https://www.virustotal.com/gui/file/5b6eedec32be2d344e61ec73a7e75c87b429ae214d95aaf14c9a5caa84d8a905/detection): 0 detections (v1.3.4)

---

## 🔨 Build

1. Clone the repository
2. Open in Android Studio
3. Sync Gradle
4. Build → Run on device (Android 8.0+ / API 26+)

From the command line: `./gradlew assembleRelease`

---

## 📦 Install

- **Obtainium** (recommended): tap the Obtainium badge at the top on your phone, or add `https://github.com/DHIRAJ-J-S/MinimalSF_Launcher` in [Obtainium](https://github.com/ImranR98/Obtainium). You get updates automatically from each new release.
- **Direct download:** get the latest APK from [Releases](../../releases).
- **F-Droid:** [get it on F-Droid](https://f-droid.org/en/packages/io.github.dhiraj_j_s.minimalsf/). New versions appear there a few days after each release.

---

## 🌍 Translations

MinimalSF is translated on [Hosted Weblate](https://hosted.weblate.org/engage/minimalsf/). Anyone can help, no coding needed: pick your language, or add a new one.

<a href="https://hosted.weblate.org/engage/minimalsf/"><img src="https://hosted.weblate.org/widget/minimalsf/app/multi-auto.svg" alt="Translation status" /></a>

## 📄 License

MIT License
```
You’re free to use, tweak, and build on this project.  
Have fun with it, break things, improve things 😁  
