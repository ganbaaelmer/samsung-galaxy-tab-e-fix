# Samsung Galaxy Tab E slow or freezing? Make it fast again

**English** · [한국어](README.ko.md) · [Монгол](README.mn.md)

Does your old Galaxy Tab E need minutes to open anything, or does it freeze while you type? It is most likely not broken.
**Google Play services**, a part of Android that keeps updating itself in the background, has become too heavy for Android 6.

**Tab E Fix** is a small free app that puts a light version from 2019 in its place. It guides you through five steps on the
tablet itself. You need no computer and no root, and your photos and files stay where they are.

<p align="center">
  <img src="docs/images/start-en.png" width="24%" alt="The app Tab E Fix with its five steps and the Start button">
  <img src="docs/images/hint-en.png" width="24%" alt="A window of the tablet, and a red hint that says which button to press">
  <img src="docs/images/done-en.png" width="24%" alt="All five steps are done">
  <img src="docs/images/home-en.png" width="24%" alt="The optional kitchen home screen with a clock, a search field, YouTube and Internet">
</p>

On the SM-T375S this was made for, a restart used to take almost three minutes, and then everything froze.
Now it takes 36 seconds, and Google results appear after 2 to 6 seconds.

## How to install it

It takes about 10 minutes. The tablet needs Wi-Fi and **Android 6** (look in **Settings → About device**).

1. **Allow the installation.** On the tablet, open **Settings → Lock screen and security**, switch on **Unknown sources** and press **OK**.
2. **Download the app.** Open the browser on the tablet, type **[is.gd/tabefix](https://is.gd/tabefix)** in the address bar and confirm with **Download** or **OK**.
3. **Install it.** Swipe down from the top of the screen and press **TabEFix.apk**. If a list of files opens, press the file with the red lightning bolt there too. Then press **Install** and **Open**.
4. **Press Start** and follow the red hints. They name the button to press in every window that opens. The last step is a restart.

After the restart, leave the tablet alone for two minutes. Then it is ready, and you can switch **Unknown sources** off again.

## What changes on the tablet

- **Google Play services** goes back to version 17.7.85 from July 2019.
- **The Play Store is switched off**, because it would bring the heavy version back. You can no longer install or update apps with it. Samsung’s Galaxy Store stays.
- **You may be signed out of your Google account.** “Find My Device” cannot find the tablet then.
- **Some Google apps may stop working**, because they want the newest Google Play services. If one asks you to update it, don’t.
- Old software has known security holes. Use the tablet for videos, recipes and searching, **not for banking**.

You can stop at any step or go back later. **Undo** at the bottom of the app switches the Play Store on again. It brings the
newest version back by itself, and the slowness with it.

## Which tablets

| Tablet | Does it fit? |
|---|---|
| Galaxy Tab E 8.0 **SM-T375S** (SK Telecom), Android 6.0.1 | Yes, it was made for this one and tested on it |
| Galaxy Tab E 8.0 **SM-T375L** (LG U+) and **SM-T378K** (KT), Android 6.0.1 | It should. Not tried yet |
| Other tablets and phones with Android 6 and a 32-bit ARM processor | It should. Not tried yet |
| Galaxy Tab E with Android 7, like most **SM-T377** and **SM-T560NU** | No |
| Galaxy Tab E 9.6 **SM-T560** and **SM-T561**, Android 4.4 | No, the app cannot be installed |

The app checks this first. If the tablet does not fit, it says so and changes nothing.

## Extras in the app

- **Open more websites.** Many websites show a warning on Android 6, because it does not know their certificate. This adds it.
- **Kitchen home screen.** A clock, one search field, and big buttons for YouTube and the internet. Searching YouTube from here took 11 seconds instead of 22.
- **Newer browser.** If Samsung Internet is old, the app opens it in Galaxy Store.

## If something goes wrong

**The tablet is too frozen to type anything.** Restart it and leave it alone for 10 minutes. Then press one thing at a time and wait for it.
If it does not react at all, hold the power and volume down buttons together for more than 7 seconds.

**The address does not open.** Type `tinyurl.com/tabefix` instead. Or download [TabEFix.apk](https://github.com/ganbaaelmer/samsung-galaxy-tab-e-fix/releases/latest/download/TabEFix.apk)
on a phone or computer and copy it to the tablet with a USB cable or a memory card.

**Play Protect warns about the app.** It does so for apps that are not from the Play Store. Press **More details**, then **Install anyway**.

**I reset the tablet and it is slow again.** A factory reset helps only until the Play Store has downloaded the heavy version again. Run Tab E Fix after the reset.

**The YouTube app does not work.** It no longer supports Android 6. Open youtube.com in the browser, or use the kitchen home screen, which does that for you.

**The internet is still slow.** If your Wi-Fi has two names, use the one with 5G or 5 GHz. In the kitchen this was made for, it is more than 100 times faster than the other one.

**Can I delete Tab E Fix afterwards?** Yes, the tablet stays fast. Only the kitchen home screen goes with it.

Anything else? [Open an issue](https://github.com/ganbaaelmer/samsung-galaxy-tab-e-fix/issues) in any language, with the model number and a photo of the screen.

## Is it safe?

- The app has no ads, needs no account and collects nothing. All its source code is in the folder [app](app).
- The light Google Play services comes from the [Internet Archive](https://archive.org/details/opengapps20190706-nanopackage). The app checks the file, and Android itself refuses it if it does not carry Google’s own signature.
- The app was tested on a real SM-T375S in December 2026. Downloading, removing and installing Google Play services and the restart took about 8 minutes there. Switching off the Play Store was done by hand on that tablet, and by the app many times on an emulator with Android 6 and Google’s own apps. Did it work on yours? Please [tell the next person](https://github.com/ganbaaelmer/samsung-galaxy-tab-e-fix/issues).

How it works and how to build it: [app/README.md](app/README.md). Free under the [MIT License](LICENSE), without any warranty.
Not made or supported by Samsung or Google.
