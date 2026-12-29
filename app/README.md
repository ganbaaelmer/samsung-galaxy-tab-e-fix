# How Tab E Fix works, and how to build it

The app is about 2000 lines of plain Java without any library, built by one small script. If you only want to repair a
tablet, read [the main page](../README.md).

## Why these tablets become slow

Google still updates Google Play services on Android 6. The Galaxy Tab E 8.0 has four slow 32-bit cores and 1.4 GB of
memory. This is what different versions did on an SM-T375S with Android 6.0.1:

| Google Play services | Result |
|---|---|
| 26.11 (it had installed itself) | Android 6 cannot compile it any more. A restart took 169 s, then everything froze |
| 21.48 | One of the four cores stayed busy, and was still busy after 11 minutes |
| **17.7.85** | A restart takes 36 s, and after about 2 minutes the processor is idle |
| 9.8.79 (from the factory) | Light, but Samsung Internet waits 5 seconds for it on every page. It wants 12.45 or newer |

The Play Store installs the newest version again by itself, so it has to stay off.

## What the app does

`Tablet.next()` looks at the tablet and says what is to be done next. Nothing about this is stored. So the app can be closed at
any moment, and it goes on in the right place.

| Step | The app | The person presses |
|---|---|---|
| 1 | downloads the light version, unpacks it and checks its SHA-256 | |
| 2 | switches Wi-Fi off, so that nothing updates itself meanwhile, and opens the window that removes the updates of Google Play services. If “Find My Device” is a device administrator, that has to end first | Deactivate, OK |
| 3 | removes the updates of the Play Store, because only the factory version can be switched off, and opens its page | OK, Disable |
| 4 | hands the light version to Android. If “Unknown sources” is off, it opens that setting first | Install |
| 5 | switches Wi-Fi on again and asks for a restart | |

Without root an app cannot press these buttons itself. So it shows the name of the right button above the window of the
system. It reads that name from the system’s own texts, so it is right in every language of the tablet. Samsung has texts of its own
for some buttons, so the app looks for those first.

The app only starts on Android 6 (API 23) with `armeabi-v7a` as the first processor type. It leaves versions of Google Play services from 12.45 up to
19 alone. These limits are at the top of `Tablet.java`.

### Where the light version comes from

[Open GApps](https://github.com/opengapps/opengapps) published it on 6 July 2019, and the
[Internet Archive](https://archive.org/details/opengapps20190706-nanopackage) keeps the package of 217 MB. The app fetches only
the 41 MB that it needs from the middle:

| | |
|---|---|
| Package | `open_gapps-arm-6.0-nano-20190706.zip` |
| Part | 41,445,000 bytes from byte 1,587,231, packed with LZMA (unpacked by `Lzma.java`) |
| Inside | 2,560 bytes of a tar archive, then the file itself with 54,878,271 bytes |
| Version | 17.7.85 (040300-253824076), signed by Google |
| SHA-256 | `4bba805ad2e9540e4d9e10800df06e4f47f1b84851fb778451d9e14097621097` |

I know of no other place that has it. If it disappears from there, please open an issue.

### Files

| File | |
|---|---|
| `FixActivity.java` | the guided screen, the hints and the extras |
| `Tablet.java` | everything that is asked about the tablet, and the order of the steps |
| `LightServices.java`, `Lzma.java` | download, unpacking, check and installation of the light version |
| `HomeActivity.java` | the kitchen home screen |
| `FastWifi.java` | moves the tablet to the 5 GHz half of the Wi-Fi |
| `Lang.java` | the language. For a new one, translate `res/values/strings.xml` and add it here |

## The kitchen home screen

It is switched off until somebody chooses it in the app.

- Typing in the search field turns the two big buttons into **Search YouTube** and **Search Google**. Enter searches Google. An address such as `recipes.com` opens directly.
- YouTube is `m.youtube.com` in Samsung Internet, because the YouTube app has given up Android 6.
- A long press on the clock shows all apps.
- To go back to Samsung’s home screen, press **Stop** in Tab E Fix.

Searching from here skips YouTube’s heavy first page. Measured with the browser already open:

| | Inside YouTube | From the home screen |
|---|---|---|
| From pressing a key to seeing the letter | 0.25 to 0.5 s, at worst 1 s | 0.11 s |
| From the first tap to the list of videos, with typing | 22 s | 11 s |

The tablet often joins the slow 2.4 GHz half of the Wi-Fi and stays there. In one place that gave 0.3 to 0.6 Mbit/s, against 93 to
95 on 5 GHz. The home screen therefore moves it to 5 GHz. The connection breaks for 5 to 9 seconds then. If there is no 5 GHz
within 20 seconds, it goes back and does not try again for 12 hours.

## What has been tested

On the real SM-T375S with Android 6.0.1 and Samsung Internet 17, on 30 December 2026: the complete way from typing the short address
to the last restart, with version 3.0. The heavy version had already been removed by hand the day before, so a private build took
17.7.85 for heavy. The app downloaded it, removed the installed one and installed it again:

| | |
|---|---|
| Installing Tab E Fix | 25 s |
| Downloading 41 MB and unpacking them | 1 min 45 s |
| Play services back to the factory version | 4 s. For 3 s of these the tablet has no Play services at all |
| Preparing the installation | 14 s |
| Installing the light version, from pressing the button | 3 min |
| Restart | 42 s |

This showed what the emulator had hidden, and version 3.1 corrects it: in those 3 seconds the app said that the tablet does not fit, the
buttons on Samsung’s page of an app have names of their own, and “Restart” has to be pressed twice. The corrected hints, the home
screen and its choice, and all measurements on this page are also from this tablet.

On the x86 emulator with Android 6, set up to look like an ARM tablet, with Google’s own apps of 2016 in the system and Google Play
services 20.15 as the heavy version: all steps with the real download, also those for the Play Store, which was off already on the real
tablet. It takes 8 presses once the app is open. The steps were tested in English, Korean and Mongolian, upright and lying. Also
tested: every window cancelled once, the app closed while downloading and while installing, Play services and the Play Store missing
for longer than usual, no internet, a connection that breaks, a wrong date, too little space, a damaged download, “Unknown sources”
off, the certificate, the home screen, and undoing it.

Not tested: switching off the Play Store with the app on a real tablet (it was done by hand there), and all other models.

## Building it

```powershell
powershell -ExecutionPolicy Bypass -File app\build.ps1 -Tools <folder with the tools>
```

This writes `TabEFix.apk` into the main folder. The tools folder has to contain:

| File | Where to get it |
|---|---|
| `jdk\jdk-17...\` (unpacked) | [Temurin JDK 17](https://adoptium.net), the zip for Windows x64 |
| `aapt2\aapt2.jar` | [aapt2 8.2.2](https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2/8.2.2-10154469/aapt2-8.2.2-10154469-windows.jar) |
| `r8\r8.jar` | [r8 8.2.42](https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.2.42/r8-8.2.42.jar) |
| `apksig\apksig.jar` | [apksig 8.2.2](https://dl.google.com/dl/android/maven2/com/android/tools/build/apksig/8.2.2/apksig-8.2.2.jar) |
| `api\android23.jar` | [Android 6.0.1 from Robolectric](https://repo1.maven.org/maven2/org/robolectric/android-all/6.0.1_r3-robolectric-r1/android-all-6.0.1_r3-robolectric-r1.jar) |

The script signs the app with `app/signing.p12`. That key is not on GitHub. Without it the script makes a new one, and then the
tablet accepts the new app only after the old one has been removed.

### Publishing a new version

1. Raise `versionCode` and `versionName` in `AndroidManifest.xml`, build, and commit `TabEFix.apk`.
2. Push, and make a GitHub release with `TabEFix.apk`.
3. Open <https://purge.jsdelivr.net/gh/ganbaaelmer/samsung-galaxy-tab-e-fix@main/TabEFix.apk>. The short address leads to the copy on
   jsDelivr, which would otherwise stay old for up to 12 hours. GitHub’s own pages do not open on Android 6 without the extra certificate.
4. After changing a README, run `python docs/build.py` (it needs `pip install markdown`). It makes the website from the three README files.
   To tell Naver, Bing and other search engines about the change, open
   `https://api.indexnow.org/indexnow?url=<address of the page>&key=649a145f5433751aaa90c4f7b6f3a71e&keyLocation=https://ganbaaelmer.website/samsung-galaxy-tab-e-fix/649a145f5433751aaa90c4f7b6f3a71e.txt`.

### Pictures and font

`art/scene.py` draws the kitchen, and `art/render.py` turns it into PNG files with the Edge browser of Windows:

```powershell
python app\art\scene.py <temporary folder>
python app\art\render.py <temporary folder>
```

Put `port.png` and `land.png` as `kitchen.png` into `res/drawable-port-nodpi/` and `res/drawable-land-nodpi/`, and `icon.png` and `fast.png` as `ic_app.png` and `ic_fix.png` into `res/drawable-nodpi/`.
The font is Nunito ExtraBold, reduced to Latin, Cyrillic and digits, under the [SIL Open Font License](assets/nunito_OFL.txt).
