# VK Browser 5730

Native Qt WebKit browser project for Nokia 5730 XpressMusic (S60 3rd Edition FP2, 240x320).

## Correct target platform

For S60 3rd Edition FP2, the documented Qt target is **Qt 4.6.3 with Qt WebKit 4.6.3**. Qt 4.7.3 is documented for S60 5th Edition and newer Symbian platform generations, not as the supported target for S60 3rd Edition FP2.

If the phone's installed-app list appears to show Qt 4.7.3, verify the exact package name and version before assuming it is the supported runtime for this device. The build kit must match the phone's platform.

## Current features in source

- Embedded QWebView browser window.
- Address bar and basic navigation.
- Multiple tabs.
- Bookmarks stored using QSettings.
- Full-screen mode.

## Compatibility warning

Qt WebKit 4.6.3 is an old browser engine. Current VK ID, Google, YouTube and other modern sites may fail because of JavaScript, TLS, certificates, codecs or browser checks. Modern-site compatibility and QR sign-in are not guaranteed.

## Build requirements

Use the legacy Qt for Symbian SDK containing the Qt 4.6.3 Symbian target and the S60 3rd Edition FP2 platform SDK/toolchain. The Qt SDK documentation lists Qt 4.6.3 for S60 3rd Edition FP1/FP2; a generic modern GitHub-hosted runner does not include this old Windows-based toolchain.

A SIS/SISX has not been built or tested yet. Do not treat source commits as an installable application. Never upload a personal signing private key or developer certificate to this repository.

See [BUILD_SYMBIAN.md](BUILD_SYMBIAN.md) for the packaging outline.
