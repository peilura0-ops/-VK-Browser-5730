# Build and package for Nokia 5730 (S60 3rd Edition FP2)

## Target compatibility

The documented Qt target for S60 3rd Edition FP2 is Qt 4.6.3 with Qt WebKit 4.6.3. Qt 4.7.3 is not the documented target for this S60 generation. Select a Qt for Symbian SDK that contains the 4.6.3 Symbian kit and the S60 FP2 platform target.

## Required environment

- Windows build environment compatible with the legacy SDK.
- Qt SDK / Qt for Symbian 4.6.3 target.
- S60 3rd Edition FP2 SDK and matching compiler toolchain.
- Qt WebKit development headers and libraries for the Symbian target.
- Symbian package tools supplied with the SDK.

The legacy Qt Symbian toolchain depends on old platform SDK components and Windows-era build tools. A normal GitHub-hosted Linux runner cannot build it. A hosted Windows runner is not automatically sufficient: it would still need a legally obtained, correctly configured legacy SDK and all matching tools. This repository does not currently have such a build runner configured.

## Create the SIS package

In the matching legacy Qt Creator:

1. Open `VKBrowser.pro`.
2. Select the Symbian device build kit for S60 3rd Edition FP2 and Qt 4.6.3.
3. Build the `release-armv5` target.
4. Use the Qt Creator deployment configuration's **Create SIS Package** step, or the SDK's documented `make sis` target.
5. Inspect the generated package and its dependency declarations.
6. Sign the package with a certificate accepted by the phone, or use a self-signed package only if the phone's installation policy allows it.

Qt's qmake normally generates the package template. Do not hand-write Qt runtime dependency UIDs without checking the generated package from the exact SDK version.

Never upload a personal signing private key, certificate, or passphrase to this public repository or to public build logs.

## Current status

The repository contains source code and this build guide only. No SIS/SISX has been compiled, signed, or tested on a Nokia 5730. Do not install a guessed or unrelated SIS package.

## Browser limitations

Qt WebKit 4.6.3 is very old. Modern VK ID, Google, YouTube, current TLS configurations, complex JavaScript and video playback may not work. The app needs real-device testing.
