<p align="center"><img src="docs/boot.gif" width="240" alt="A ring made of ASCII characters, turning"></p>

<h1 align="center">Symbol</h1>

<p align="center">A home screen for Android drawn with characters.</p>

<p align="center">
  <a href="https://github.com/obhateion/symbol-launcher/releases/latest"><img src="https://img.shields.io/github/v/release/obhateion/symbol-launcher?style=flat-square&label=download&color=ff8a3d" alt="Download the latest release"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-1c1c1e?style=flat-square" alt="Android 11 or newer">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-1c1c1e?style=flat-square" alt="Apache 2.0 license"></a>
</p>

Quiet text, ASCII art that moves, one accent color for the whole phone, and an editor where every element can be dragged, resized and restyled.

![Four home screens: widgets, a big clock over ASCII art, a list of apps as text, and apps in columns](docs/home.png)

## What it does

- **Two characters.** Terminal is quiet text. Standard has widgets. Each keeps its own screen and look.
- **A free grid.** Hold an empty place to open the editor, then drag and resize: clock, date, apps, search, music, battery, year, art, folders and Android widgets.
- **Folders.** Start empty; drop apps on them. As one icon, or larger with the apps right on the screen.
- **Android widgets** of any app, on either home screen.
- **Sections** in the app list, named and collapsible.
- **Keys**, a sound theme of mechanical key switches, each sound with its own vibration. Vibration on or off and its strength in one place.
- **Living ASCII art.** Torus, wave, rain, stars and more, or your own pictures turned into characters.
- **One accent.** One color and five strengths, from gray to pure.
- **Lock screen** in the same style, with its own layout.
- **Fonts.** Geist and Geist Mono inside, a set of display fonts, and your own files.
- **Theme files.** Everything in one `.symbol` file to keep or share.
- **A first-run tour** that works on a draft. Your screens change only at the end.

### Lock screen

![Four lock screens: a clock over a ring, dials, a cube, and a big clock](docs/lock.png)

## Install

Download the APK from [Releases](../../releases) and open it. Android 11 or newer. The tour starts by itself; after it, **Phone setup** takes Symbol beyond its own screens.

![The welcome screen, the lock screen step, and the phone setup before and after](docs/screens.png)

| | With root | With a pairing code | By hand |
|---|:-:|:-:|:-:|
| Home screen, lock screen¹, song titles | ✓ | ✓ | ✓ |
| Colors of the whole phone² | ✓ | ✓ | |
| One lock screen clock³ | ✓ | ✓ | |
| Dark recent apps⁴, boot animation⁴ | ✓ | | |
| Keys: lock, charging and tap sounds, vibration of notifications and calls⁴ | ✓ | | |

¹ The lock screen needs Android 14. ² Android 12. ³ AxionOS only. ⁴ If the phone has the usual AOSP parts for it. Without root, setup offers a dark wallpaper instead, which darkens recent apps on phones that show the wallpaper there.

- **Root:** KernelSU, Magisk or APatch. Allow it once and press *Set up everything*. The boot animation and recents color come as a module, so the system partition is not changed. You can take root away from Symbol afterwards.
- **Pairing code:** Symbol pairs with the phone's own wireless debugging. You type six digits into its notification. No computer needed, and wireless debugging is switched off at the end.
- **Undo all** is on the last screen of Phone setup.

Steps that a phone does not have are marked *Not on this phone* and skipped.

### Tested on

Redmi Note 8 Pro (begonia), AxionOS 2.9, Android 16, KernelSU Next. Other phones should work, but nobody has tried yet. [Tell how it went on yours](https://github.com/obhateion/symbol-launcher/issues/new/choose), good or bad.

## Permissions, honestly

| Permission | Why |
|---|---|
| Network | Only to reach the phone's own wireless debugging during setup. Symbol sends nothing anywhere |
| Notification access | Android gives the current song title only to apps that have it. Symbol contains no code that reads notifications |
| Notifications, foreground service | The field for the pairing code |
| Secure settings | Given by the setup: the system palette and the lock screen clock |
| Modify system settings | Ringtone, notification and alarm sound of the Keys theme, vibration on or off and its strength. The old values are kept and come back with *Phone default* |
| Vibration | The short kick under your finger with Keys |
| Widgets | Android asks once before Symbol may show an app's widget |
| Root | Only for the steps above, only when you press the button |

## Build

JDK 17 and the Android SDK (platform 35, build tools 35). No Gradle.

```sh
export ANDROID_HOME=~/Android/Sdk
./build.sh
```

The result is `symbol.apk`, signed with a throwaway key. It cannot update an installed release: uninstall that one first, and save a theme file before you do.

`src` is plain Java without libraries, except for Conscrypt, which the pairing needs. `test` holds on-device checks, `test-jvm` checks the pairing math on a computer.

What changed in each version: [CHANGELOG](CHANGELOG.md).

## Thanks

- **[AxionOS](https://github.com/AxionAOSP)** by the AxionAOSP team, based on LineageOS: the system Symbol was made on and for. The Redmi Note 8 Pro build is maintained by **Saikrishna**.
- [Conscrypt](https://github.com/google/conscrypt) and BoringSSL by Google.
- The authors of the fonts, named in the licence next to each one.

Symbol is an independent project. It is not part of AxionOS and not endorsed by its team.

Written together with [Claude Code](https://claude.com/claude-code).

## License

Copyright 2026 obhateion. [Apache 2.0](LICENSE). Fonts are under the SIL Open Font License. See [NOTICE](NOTICE).
