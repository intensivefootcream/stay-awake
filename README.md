<p align="center">
  <img src="docs/images/banner.png" alt="Stay Awake: keep any Android device awake, even a Galaxy tablet in Samsung DeX" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Download APK" src="https://img.shields.io/badge/Download-APK-C8813A?style=for-the-badge&logo=android&logoColor=white"></a>
  &nbsp;
  <a href="#compatibility"><img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3B2418?style=for-the-badge"></a>
  &nbsp;
  <a href="../../releases/latest"><img alt="Size under 100 KB" src="https://img.shields.io/badge/Size-under%20100%20KB-3B2418?style=for-the-badge"></a>
  &nbsp;
  <a href="#one-time-setup-what-each-permission-is-for"><img alt="Internet: update check only" src="https://img.shields.io/badge/Internet-update%20check%20only-2E9E5B?style=for-the-badge"></a>
</p>

<p align="center"><b>Keep your Android device awake, even a Galaxy tablet in Samsung DeX.</b><br>Tap one tile and the screen stays on until you tap it again. Phones and tablets, Android 10 and newer.</p>

---

## The problem

You're reading, presenting, following a recipe or watching a dashboard on your phone or tablet. Then the screen goes dark in the middle of it. In **Samsung DeX** it's worse, because many keep-awake apps simply stop working there.

The usual fixes don't help much:

- **"Keep screen on" apps.** Most use a single *wake lock*, which is a polite request to the system. Aggressive battery management on many phones, and the new Samsung DeX in One UI 8, can ignore it. The app says it's on, but the screen still turns off.
- **Developer options → Stay awake.** It only works **while charging**, and it's buried in a hidden menu.
- **Changing the screen timeout to 10 minutes.** You have to remember to change it back, and it applies everywhere, all the time.
- **"Keep screen on while viewing".** It depends on the front camera seeing your face. It doesn't help with a device on a stand across the desk, and not every phone has it.

## The fix

**Stay Awake doesn't rely on one method. It uses three at once**, so if your device or DeX ignores one, the others still hold.

```mermaid
flowchart LR
    T["☕ Tap the tile"] --> S["Stay Awake service"]
    S --> A["1 · Wake lock<br/><sub>the classic method</sub>"]
    S --> B["2 · Invisible keep-screen-on window<br/><sub>on every display, like a video player</sub>"]
    S --> C["3 · Screen timeout raised<br/><sub>your own value saved and restored</sub>"]
    A & B & C --> R(["Screen stays on"])
```

The second method is the most reliable of the three, and the one that matters in DeX. Video players keep the screen on with a real window that asks to stay on, and Android has to respect that. Stay Awake places a **1×1 pixel transparent window** with the same request on **every display**, including an external monitor. It adds it again automatically when you plug a monitor in or out. You can't see or touch it.

## What makes it different

| | Typical keep-awake app | **Stay Awake** |
|---|---|---|
| How it keeps the screen on | Usually a single wake lock | **Wake lock + keep-screen-on window + timeout override** |
| Works on | Varies | **Any Android 10+ phone or tablet, any brand** |
| Samsung DeX (One UI 8) | Wake lock may be ignored | **Uses a real window, the same way video players do** |
| External monitor | Often only the main display | **Every connected display, updated when you plug in or out** |
| Your screen-timeout setting | Left alone, or changed and not restored after a crash | **Saved first, always restored, even after a reboot** |
| Quick Settings tile | Sometimes | **Yes. Shows time left; long-press opens the app** |
| Auto-off | Varies | **∞, 15 min, 30 min, 1 h or 2 h** |
| Updates | Usually none for sideloaded apps | **Built in: a daily check, one tap to update, and it can be switched off** |
| Internet, ads, tracking | Varies | **No ads, accounts or tracking. Internet is used only for the update check** |
| Size | Usually several MB | **Under 100 KB, no third-party libraries** |

## Previews

<table>
  <tr>
    <td width="38%" valign="top"><img src="docs/images/preview-app.png" alt="Stay Awake main screen"><br><sub><b>The app:</b> status, duration and a one-time setup checklist</sub></td>
    <td valign="top">
      <img src="docs/images/preview-tile.png" alt="Stay awake tile in Quick Settings"><br><sub><b>Quick Settings tile:</b> tap to switch on/off, long-press to open the app</sub>
      <br><br>
      <img src="docs/images/preview-notification.png" alt="Stay Awake notification with countdown and Turn off button"><br><sub><b>Notification:</b> live countdown, the time it turns off, and a Turn off button</sub>
    </td>
  </tr>
</table>

<sub>Previews are drawn from the app's own layout, colours and text. Device screenshots will follow.</sub>

## Install

1. Download **`StayAwake.apk`** from the [latest release](../../releases/latest).
2. Open it on your phone or tablet. If Android asks, allow your browser or file manager to **install unknown apps**.
3. Open **Stay Awake** and go through the **one-time setup** list (about a minute).

## One-time setup: what each permission is for

| Permission | Why | Needed? |
|---|---|---|
| **Display over other apps** | Places the invisible 1-pixel keep-screen-on window: the most reliable method, and the one DeX respects. | **Strongly recommended** |
| **Modify system settings** | Raises the screen timeout while on, then restores your value. | Recommended (backup method) |
| **Notifications** | Shows the "Screen is staying on" notification with a Turn off button. | Recommended |
| **Ignore battery optimisation** | Stops your device from putting the app to sleep in the background. | Recommended |
| **Install unknown apps** | Lets Stay Awake install its own updates. Android asks the first time you tap **Update**. | Only for updates |
| **Internet** | Granted automatically. Used only to check this app's GitHub releases. | Only for updates |
| **Quick Settings tile** | The app's **Add** button puts the tile in your panel for you. | Your choice |

> 🔒 **Privacy:** the only network request Stay Awake makes is a once-a-day check of [its own releases page](../../releases) on GitHub, and you can switch it off in the app under **Updates**. It sends no data about you or your device; GitHub sees an ordinary request, like any visit to its site. No accounts, ads or analytics. The source code is all here.

## Using it

- **Tap the tile** to turn it on or off. It shows *Until turned off* or the time left.
- **Long-press the tile** to open the app and pick a duration (∞, 15 min, 30 min, 1 h or 2 h).
- **Turn off** from the tile, the app or the notification.
- When it turns off, your normal screen timeout comes back automatically.

### Updates

From version 1.4, Stay Awake checks GitHub for a new version once a day when you're online, and shows a notification when one is out. Tap it, or **Update to …** in the app, and Stay Awake will:

1. Download the new version from this repository's releases
2. Check it: GitHub's SHA-256 checksum, the package name, a higher version, and **the same signing key as your installed app**
3. Hand it to Android, which shows its usual **Update** prompt

Nothing installs without your tap, and Android itself refuses any update that isn't signed with the same key. You can turn off the daily check or run **Check now** in the app's **Updates** section. Pre-releases are ignored.

*Coming from 1.3 or earlier? Install 1.4 by hand once; after that, updates come to you.*

### Control from Aster

With Stay Awake 1.3 or newer and the latest [Aster](https://github.com/intensivefootcream/aster) installed, type a command in Aster and press Enter. Aster shows a short result and you're straight back to work; the Stay Awake screen never opens.

| Type in Aster | What happens | Aster shows |
|---|---|---|
| `awake on` | On, using your saved duration | *On for 1 h* / *On until turned off* |
| `awake 30` | On for 30 minutes (re-times a running session) | *On for 30 min* |
| `awake 2h` | On for 2 hours | *On for 2 h* |
| `awake off` | Off, timer cleared | *Off* |
| `awake toggle` | Switches, based on whether it's really running | *On …* / *Off* |
| `awake status` | Nothing changes | *Off* / *On · 42 min left* |

Durations from Aster can be 1 minute to 24 hours, and they never change your saved default. Set up Stay Awake's permissions in its own app first. Aster only reports success once Stay Awake has confirmed that the screen is being kept on.

**Security:** the control point only accepts the official, signed Aster app. Stay Awake checks the calling package and Aster's release certificate, and ignores any identity claimed in the request. Other apps, scripts and `adb` commands are refused, and nothing changes. It adds no new permissions.

## Troubleshooting

<details>
<summary><b>The screen still turns off (on my phone, or in DeX)</b></summary>

Open the app and check that **Display over other apps** shows **✓ Done**. That's the most reliable method, and the one DeX relies on. Also allow **Ignore battery optimisation**, so your phone or tablet doesn't stop the app in the background. Some brands have an extra battery setting per app; set Stay Awake to *Unrestricted* there too.
</details>

<details>
<summary><b>I can't find the tile</b></summary>

Tap **Add** next to *Quick Settings tile* in the app. Or swipe down twice, tap the **pencil (Edit)** and drag **Stay awake** into your panel.
</details>

<details>
<summary><b>Android warns about installing an unknown app</b></summary>

That's normal for any app installed outside the Play Store. Allow it once for the app you downloaded it with.
</details>

<details>
<summary><b>My screen timeout changed after a crash</b></summary>

Stay Awake saves your original timeout *before* changing it and restores it when you switch off, when the app is updated, and after a reboot. If you ever need to, open the app and switch it on and off once.
</details>

## Build from source

Requires JDK 17+, Gradle 8.9+ and the Android SDK (platform 35).

```bash
gradle :app:assembleRelease
# → app/build/outputs/apk/release/app-release.apk
```

Every push to `main` is also built by GitHub Actions. The APK appears under **Actions → latest run → Artifacts**.

### How the code is organised

| File | What it does |
|---|---|
| [`AwakeService.java`](app/src/main/java/app/stayawake/AwakeService.java) | Foreground service that runs the three keep-awake methods |
| [`AwakeTileService.java`](app/src/main/java/app/stayawake/AwakeTileService.java) | The Quick Settings tile |
| [`TimeoutOverride.java`](app/src/main/java/app/stayawake/TimeoutOverride.java) | Saves, raises and restores the system screen timeout |
| [`MainActivity.java`](app/src/main/java/app/stayawake/MainActivity.java) | Main screen and setup checklist |
| [`BootReceiver.java`](app/src/main/java/app/stayawake/BootReceiver.java) | Restores your timeout after a reboot or update |

## Compatibility

Works on **any Android phone or tablet running Android 10 or newer**, from any brand.

It was designed with the hardest case in mind: a **Galaxy Tab S11 Ultra** on **One UI 8 (Android 16)**, in both tablet mode and **Samsung DeX**, including an external monitor.

If it doesn't hold the screen on for your device, please [open an issue](../../issues) with your phone model and Android version.

## Licence

[MIT](LICENSE). Free to use, change and share.

<p align="center"><img src="docs/images/logo-128.png" width="64" alt="Stay Awake logo"></p>
