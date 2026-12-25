# Privacy notice

Pocket Zen is a one-person community project. This page says what the app stores on your phone and what it sends over the network, based on reading the source code of version 1.2.0 (GeckoView 162.0.20261214154921).

**How to read it.** Every claim below is one of three kinds:
- **Verified from the app's code**: the file and line are given, so you can check it.
- **Verified from Mozilla's source, but not for this exact version**: see [What Gecko does by itself](#what-gecko-does-by-itself).
- **Not verified**: marked as such.

**A network capture on a device has not been done yet.** Nobody has recorded the app's traffic on a phone, so nothing here has been confirmed by watching the wire. Treat the "what leaves your device" lists as what the code and Gecko's published defaults say, not as a measured result.

The project has no server, no account system and no analytics. The only parties the app contacts on its own are listed below.

## What stays on your device

| Data | How it is kept |
|---|---|
| Open tabs, tab groups, workspaces, history, bookmarks, add-on list | A local Room (SQLite) database, `zen_browser.db`. **It is not encrypted**: there is no database encryption library in the app (`app/src/main/java/app/zen/browser/db/ZenDatabase.kt:76,84`). Android keeps other apps out of it; someone with root or a full device image can read it. |
| Saved passwords | The password field is encrypted with AES-256-GCM. The key is created inside the Android Keystore and never leaves it (`passwords/PasswordCipher.kt:16-56`). The site address and user name next to it are stored unencrypted (`model/SavedLogin.kt:13-23`). The key does not require a screen lock or biometric to be used by the app. Revealing or copying a password asks for biometric or device credential, and needs a device screen lock (`ui/settings/PasswordAuthentication.kt:25-41`). The list of sites and user names is visible without it. Copied passwords are flagged sensitive on the clipboard on Android 13 and later (`ui/settings/PasswordSettings.kt:196`). |
| Private tabs | Kept in memory only and never written to the database (`ui/main/MainViewModel.kt:218`). They use Gecko's private mode (`gecko/ZenGeckoSession.kt:84,88`) and are not added to history. The app saves no logins for them and takes no thumbnails of them (`ui/main/MainViewModel.kt:1210`). A site permission you allow in a private tab lasts only for that tab. What Gecko does with private-mode storage inside its own profile is **not verified**. |
| Locked tabs passcode (optional) | Stored as a salted PBKDF2-HMAC-SHA256 hash (100,000 rounds) in the app's settings (`prefs/PrivatePasscode.kt:19-20,62`). It only gates what you lock on the screen: tab groups and private tabs. "Lock all private tabs" is a setting (on for a phone that had a passcode before it existed, off for a passcode set later); with it off, you can lock single private tabs. Each locked group or locked private tab opens on its own with the passcode, and all of them lock again when you leave the app. Pages in a locked group are not added to history or Recently closed and get no thumbnail (pages you visited before the group was locked stay in History and in address suggestions until you clear them), and locked private tabs keep their cookies apart from the other private tabs (`ui/main/TabLocks.kt`, `ui/main/PrivateTabs.kt`). It does not encrypt anything. |
| Passwords the app suggests | A suggested password is made on the phone from the system's secure random generator. It exists only in memory while the sheet is open and is not logged. It is saved only if you tap save, and then like any saved password (`passwords/PasswordGenerator.kt`, `ui/main/PagePromptUi.kt`). |
| Site search | The address bar can search one site directly (Wikipedia, YouTube, GitHub and others). The list is built into the app and nothing is fetched. Nothing is sent while you type; the text goes out only when you submit it, to that site's own search address (`ui/main/SiteSearch.kt`). |
| Home screen widget | A search bar, New tab and New private tab. It stores nothing and shows no tabs or history; a tap only opens the app (`ui/widget/SearchWidget.kt`). |
| Settings | Android DataStore, `zen_preferences`. |
| Welcome record | A small file that remembers you have used the app, so a reinstall can greet you back. It holds the app name, a format version and two times: when it was first created and when it was last refreshed, both set by the welcome screens or an upgrade, not each time you browse. Nothing else (`onboarding/ZenMarker.kt:14-26`). One copy is in the app's private storage. On Android 10 and later the app also tries to save a second copy in your shared Documents folder, normally `Documents/Pocket Zen/pocket-zen-identity.json`; if you picked an existing record during the welcome, it updates that file instead (`onboarding/MarkerStore.kt`). The shared copy **stays after you uninstall** the app; delete it yourself if you do not want it. |
| Recently closed | The same database, table `recently_closed`: the last 25 tabs you closed, for up to 30 days, each with its title, address, user agent and the page's back/forward history, so a reopened tab can go back (`ui/main/RecentlyClosedStore.kt`, `model/RecentlyClosedTab.kt`). Not encrypted. Private tabs and tabs in a locked group are never added. An entry older than 30 days is not listed or reopened, even while the app runs. Older entries are deleted when the list is full, after 30 days, and by Delete browsing data and Clear on exit (history or open tabs). |
| Files you give a page | When a page asks for a file and you pick one, the app copies it into its cache (`cache/upload`) and hands the copy to the page. Gecko does not say when it has finished reading it, so the copy stays until that tab's session closes, or until the next app start, which deletes all of them (`gecko/UploadCopies.kt`, `gecko/PagePrompts.kt`). Not encrypted. |
| Tab thumbnails | App cache folder (`ui/main/ThumbnailStore.kt:37`). Android may clear it. |
| Downloads | The shared Downloads folder (MediaStore) on Android 10 and later. On Android 8 and 9 the app's own external Downloads folder, which uninstalling deletes; an unfinished download sits there in a `.partial` folder until it is complete (`service/DownloadFiles.kt`). The app asks for no storage permission (`AndroidManifest.xml:13-14`). A paused or failed download from a normal tab is stored with its address, file name and progress, and the id of its tab and group so a later lock can hide it (table `download_jobs`) until it is finished or cancelled, or you clear history. Downloads from private tabs and locked groups are never stored there, and while they run their notification and lists say only "1 file"; the finished file keeps its own name in the Downloads folder and on the Downloads screen (`service/DownloadService.kt:60`). Clearing history also forgets a download that is still running, so its next progress write does not store it again. |
| Bookmark folders | Folder names and their order are in the same database (table `bookmark_folders`: id, name, sort order, created time), and each bookmark has a `folderId` (`db/ZenDatabase.kt:104-114`, `model/BookmarkFolder.kt:12-16`, `model/Bookmark.kt:17`). Not encrypted. They are in Auto Backup, because the whole database is copied except saved logins (`backup/DbBackup.kt:241-270`). |
| Sites remembered as "desktop site" | A list of host names in your settings (`zen.sites.desktop`), up to 500, newest kept (`prefs/PrefKeys.kt:96`, `ui/main/DesktopSites.kt:11,38-42`). It is saved only from normal tabs. A choice made in a private tab or a tab of a locked group lives in memory for that tab only (`ui/main/MainViewModel.kt:1664-1697`, `ui/main/DesktopSites.kt:41`). The list is in Auto Backup, since only the passcode is removed from settings (`backup/DbBackup.kt:273-278`). The Site settings screen lists it and can clear it (`ui/settings/SettingsActivity.kt:679-687`). |
| Mods (Settings > Appearance) | Toolbar height, address-bar shape, reader font, spacing and width, pull to refresh and haptics, each one setting in your settings file (`prefs/PrefKeys.kt:48-58`, `prefs/Mods.kt`). They are layout choices only: no per-site rules or scripts are stored, and the code reads no network address for them. In Auto Backup with your settings. |
| Save as PDF | The menu's Save as PDF turns the open page into a PDF through the engine and saves it as an ordinary download, so it ends up in Downloads like any other (`ui/main/MainViewModel.kt:1630-1656`, `gecko/ZenGeckoSession.kt:755-756`). It is not offered in private tabs (`ui/main/SavePdf.kt:17`). |
| Cookies, site data, web cache | Kept by GeckoView in its own profile inside the app's private storage. The app code does not touch them; their exact location is **not verified**. |

Clear tabs, history and site data from Settings > Browsing data. Uninstalling the app removes its private storage. On Android 10 and later, files in Downloads and the shared welcome record in Documents stay.

**Clear on exit** (a switch in Settings, off by default (`prefs/PrefKeys.kt:99`); `privacy/ClearOnExit.kt`). When on, it deletes the items you chose: history, site data, cache and, if you pick it, open tabs (those of locked groups too, but not Essentials or pinned tabs). Choosing history or open tabs also empties Recently closed. Default choice: history, site data and cache (`ClearOnExit.kt:47-55,185-219`). It never deletes passwords or bookmarks (`ClearOnExit.kt:57-62,188`). It runs when you Quit or back out of the last screen, or at the next start after a swipe from Recents, a kill or a crash. Switching to another app or rotating does not clear (`ClearOnExit.kt:139`). If you come back before a clear has finished, the browser stays closed (a clearing screen) until the engine answers; if it has not answered after 60 seconds the app restarts itself, skips the clear that once and tells you "Couldn't clear everything. Will retry" (`ClearOnExit.kt`). Limits: a run that is killed only clears at the next start; Downloads you saved, the remembered desktop sites and your settings are not touched; and a failed delete leaves the pending flag, so it is tried again.

**Glance** (a link preview card over the current tab). It loads the page exactly like a normal visit: the site sees your IP address and sets cookies. From a normal tab the visit is recorded in history; from a private tab the card is a private session and writes nothing to history (`ui/main/MainViewModel.kt:441-446`, `ui/main/GlanceLogic.kt:21-22`). It closes if you switch tabs or the private tabs are hidden again (`MainViewModel.kt:247,263,320`).

**Launcher shortcuts** (New tab, New private tab, Bookmarks, Downloads) are static shortcuts to a component that is not exported (`res/xml/shortcuts.xml`, `AndroidManifest.xml:93-99`). They carry no data, and the private-tab shortcut opens a tab only after the passcode while private tabs are locked (`ui/main/MainActivity.kt:311`, `ui/main/MainViewModel.kt:283-288`).

Importing from Firefox reads only the files you pick (`importer/`).

## What leaves your device

These are the ones I found. Page loads are the part you drive.

| What | To whom | When | Can you turn it off |
|---|---|---|---|
| **Pages you open and the searches you type** | The sites, and the search engine you chose (DuckDuckGo by default; Google, Startpage, Brave or a custom HTTPS address) | When you load a page or search. The search text is URL-encoded into the engine's address (`ui/main/AddressInput.kt:34-40`). | Choose another engine in Settings > General. There are no network search suggestions: suggestions come from your own history and bookmarks (`ui/main/MainViewModel.kt:589-604`). |
| **Update check**: `GET https://api.github.com/repos/oauracle/pocket-zen/releases/latest` | GitHub | At most once every 24 hours, when the app is opened (`updates/ReleasePolicy.kt:10-15`, `ZenBrowserApp.kt:88`). Sends no cookies or app data; the request carries the user agent `Pocket-Zen` (`updates/ReleaseUpdates.kt:87-90`). GitHub sees your IP address, as any website does. | Yes: Settings > About > Check for updates (preference `zen.updates.enabled`, on by default). The "Check for updates" button still checks once when you tap it, even with the switch off (`ReleaseUpdates.kt:65`). |
| **Add-on installs** | `addons.mozilla.org` only | When you install an add-on (`gecko/ExtensionState.kt:10`, `gecko/Extensions.kt:316-322`). | Do not install add-ons. |
| **Add-on updates** | Mozilla's add-on service (`addons.mozilla.org`, inferred) | Once every 24 hours, only if you have add-ons installed (`gecko/Extensions.kt:446-477`). | Not in the app. Remove your add-ons. |
| **Translation models** | Mozilla, through GeckoView's translation feature | When you translate a page in a language pair whose model is not on the phone yet (`gecko/Translations.kt:32-70`, `PageTranslations.kt:100`). The host name lives inside GeckoView and was **not verified**. Opening the Translate sheet or the models screen can also fetch the language or model list (`ui/main/TranslationUi.kt:83`, `ui/settings/SettingsViewModel.kt:108`), probably from Mozilla (inferred). Page text is translated on the device: that rests on GeckoView's design and a code comment (`Translations.kt:21`), not on a check of the engine. | Do not use Translate. |
| **Add-ons you install** | Whatever servers the add-on uses. uBlock Origin, offered in Settings, downloads its filter lists from third-party hosts. | While the add-on runs. Add-ons can contact any server their permissions allow; this page cannot list them. | Remove the add-on, or turn it off in Settings > Extensions. |
| **Website link** | `pocket-zen.pages.dev` | Only if you tap Settings > About > Website. | Do not tap it. |
| **Google Auto Backup** | Your Google account's backup | If Android backup is on for your phone. See [Backup](#backup). | Turn off Android backup for the app or phone. |
| **What Gecko does by itself** | See the next section. | | |

The app contains no analytics, telemetry, crash-upload, advertising or tracking code and no such library (code search, `app/build.gradle.kts`, 2026-12-20). A crash restarts the tab locally (`gecko/ZenGeckoSession.kt:363-368`) and sends nothing. If Android reclaims a tab's page process to free memory, the tab is restored quietly (`gecko/ZenGeckoSession.kt:369-380`).

## What Gecko does by itself

GeckoView is Mozilla's browser engine. The app sets almost none of its background behaviour: its settings are content blocking, cookie behaviour, HTTPS-only, Global Privacy Control, a few performance and login-filling options (`gecko/EngineSettings.kt:90-102`, `gecko/GeckoPrefs.kt`). The app sets **no** preference for telemetry, Safe Browsing, Remote Settings, connectivity checks, captive-portal checks, DNS-over-HTTPS, or location. So Gecko's own defaults decide those.

I read those defaults in Mozilla's public source. **I read the `main` branch of `mozilla-firefox/firefox`, not the tag for GeckoView 162**, so a value may differ in the shipped version. Sources: `modules/libpref/init/StaticPrefList.yaml` and `mobile/android/app/geckoview-prefs.js` on <https://github.com/mozilla-firefox/firefox>.

| Behaviour | Default found | Confidence |
|---|---|---|
| Telemetry and health report upload (`datareporting.healthreport.uploadEnabled`, `toolkit.telemetry.unified`) | Off | Read in source (main) |
| Glean telemetry and the GeckoView telemetry delegate | No default found. The app sets no delegate. | **Not verified** |
| Crash reports | GeckoView uploads crash reports only through a crash-handler service the app provides. The app provides none. | Inferred from the GeckoView javadoc |
| **Safe Browsing** (`browser.safebrowsing.malware.enabled`, `.phishing.enabled`, and the `features.*.update` lists) | **On.** The engine downloads block lists to check pages locally. Malware and phishing checks are on, download checks are off. The app does not turn this off. | Read in source (main) |
| Add-on update checks (`extensions.update.enabled`, daily) | On | Read in source (main) |
| Captive-portal detection (`network.captive-portal-service.enabled`) | Off | Read in source (main) |
| DNS-over-HTTPS (`network.trr.mode`) | Off (0) | Read in source (main) and javadoc |
| Search suggestions and search-engine updates (`browser.search.suggest.enabled`, `browser.search.update`) | Off | Read in source (main) |
| Certificate revocation (`security.OCSP.enabled`, CRLite mode) | OCSP value 2 on Android, CRLite mode 2. What each value sends was not decoded. | Read in source (main); meaning **not verified** |
| DNS prefetch (`network.dns.disablePrefetch`) | Prefetch on | Read in source (main) |
| Remote Settings, Normandy and add-on blocklist sync | Not found in the files read. Gecko likely uses Remote Settings for some of the lists below. | **Not verified** |
| Tracking-protection lists and CRLite certificate filters | The app turns tracking protection on (`gecko/ZenGeckoSession.kt:90`, `gecko/EngineSettings.kt:57-66`). Gecko keeps these lists up to date in the background, probably from Mozilla (inferred). | **Not verified** |
| Connectivity check (`network.connectivity-service.enabled`) | Not found. It may be on and may contact a Mozilla detection host. | **Not verified** |
| Network-based location lookup | Not found | **Not verified** |

What this means in plain words:
- The engine's **telemetry upload is off** by default in what I read. That is the basis of the "no usage data" wording in the app. It does not mean Gecko makes no other requests.
- **Safe Browsing is on**, so the engine downloads Safe Browsing block lists in the background (Google's lists, fetched by Gecko). Which hosts, and exactly what is sent, **have not been verified**. Safe Browsing is designed to match list entries on the device and not to send the URLs you visit, but that is the provider's design, not something checked here.
- Mozilla could also be contacted for items marked "not verified". **Do not read this page as a promise that GeckoView sends nothing to Mozilla.**
- Location: websites can ask for your location. If you allow it, Gecko may use a network location service. The app asks Android for the permission only when a site asks (`gecko/SitePermissions.kt:13-18`, `ZenGeckoSession.kt:446-466`).

## Permissions

Declared in `AndroidManifest.xml:6-23`:
- **Internet, network state**: load pages, run the update check, show the offline page.
- **Location, camera, microphone**: only for a website that asks. Camera and microphone are asked every time and never remembered (`gecko/SitePermissions.kt:18`). Location can be remembered: in a normal tab you can choose "Always allow", which Gecko saves until you clear it in Settings > Site settings (`gecko/ZenGeckoSession.kt:453`, `ui/main/MainViewModel.kt:574`).
- **Notifications**: the "update available" notice.
- **Biometric**: unlock the passwords screen.
- **Foreground service, wake lock**: downloads and background media playback.
- Also declared with no use found in the code: boot completed, vibrate, audio settings, Wi-Fi state.

## Backup

Google Auto Backup is on (`AndroidManifest.xml:36-42`). It uploads a cleaned copy of: the database without saved logins, stopped downloads, private tabs, locked tab groups (while a passcode is set) and the page history of closed tabs, your settings with the private-tabs passcode removed, and the onboarding marker, also for device-to-device transfer (`backup/DbBackup.kt:191-270`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`). **Tabs, history, bookmarks, bookmark folders and workspaces are in that copy**, and so are your settings (including the remembered desktop sites and the Clear on exit choices), so they are stored with your Google account under Google's terms. Saved passwords and the passcode are not. A restore gives you no passwords and no passcode.

**Export backup** (Settings > General) writes one file to the place you pick, with the same cleaned copy. Nothing is uploaded by the app. With a password the file is encrypted (AES-256-GCM, key from PBKDF2). Without a password, anyone who has the file can read it. The tabs of locked groups go into the file only when it has a password **and** you type the locked tabs passcode; otherwise they are left out. The date, app version and database version stay readable. **Restore backup** replaces tabs, bookmarks, history and settings, and keeps this phone's saved passwords and passcode. On a phone without a passcode, locked groups in the file are left out, and the app says so before it restores (`backup/BackupFile.kt`, `backup/BackupRestore.kt`). **Export bookmarks** writes a plain HTML file.

A separate adb-only export (`backup/DbBackup.kt:56-80`, `backup/DbBackupReceiver.kt`) copies the raw database, including the password ciphertext and the passcode hash, to the app's external files folder (`Android/data/app.zen.browser/files/backup/`), where it stays until someone deletes it (`DbBackup.kt:312`). It is not part of Auto Backup and can only be started from a computer connected over USB (`DUMP` permission).

## What is not here

No account, no sign-in, no sync service, no advertising, no sale of data. The project has no server that receives anything from the app.

## Still to do

1. Record the app's network traffic on a device (cold start, a few page loads, a translation, an add-on install) and list every host that is not a page you visited. Until then this page is a code reading, not a measurement.
2. Read the Gecko preference defaults for the 162 tag and the GeckoView AAR (the "not verified" rows).

## Changes and contact

This file is in the repository and every change is in its git history. Questions or corrections: open an issue. For a security problem use the process in [SECURITY.md](SECURITY.md).
