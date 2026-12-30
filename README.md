# Steadfast Installer

A small Android app that downloads [Steadfast Launcher](https://github.com/spignelon/steadfast-launcher) from its official GitHub releases and installs it. It is a temporary way to get Steadfast until it is on Google Play.

## What it does

1. Asks the GitHub API for the latest Steadfast releases.
2. Offers the latest **stable** release, and the latest **nightly** (pre-release) when it is newer.
3. Downloads the APK over HTTPS from `github.com/spignelon/steadfast-launcher` only.
4. Refuses the file unless it is `app.steadfast.launcher` **signed with Steadfast's own key**.
5. Hands it to Android's package installer. Android shows its usual screen and you confirm.

## Permissions

- **Internet:** to read the release list and download the APK.
- **Install unknown apps:** you switch this on for the installer when it first asks. You can switch it off again, or uninstall the installer, once Steadfast is installed.

It collects nothing and has no ads or analytics. Android may still warn you, and Play Protect may block or flag an install; the installer does not turn off or change any Android protection.

Steadfast's optional App guard, usage timer and bedtime features use Android's Accessibility permission. It stays off unless you switch it on.

## Install

Download the APK from [the latest release](https://github.com/spignelon/steadfast-installer/releases/latest), open it, and allow your browser to install it.

Signing certificate SHA-256 of the installer:

```
d2d0e0598b5f5aacb59968503187f06275cc69b8036ab5c45b41542158dc67c7
```

## Build

```
./gradlew testDebugUnitTest lintDebug assembleRelease
```

The release is signed with the key described in `~/.config/steadfast-installer/keystore.properties`; without it the release APK is unsigned.

## Licence

[GPL-3.0](LICENSE). The licence covers this installer, not Steadfast Launcher, which has [its own licence](https://github.com/spignelon/steadfast-launcher/blob/main/LICENSE.md).
