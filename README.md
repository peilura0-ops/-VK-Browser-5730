# VK Browser 5730

Native Qt WebKit browser project for Nokia 5730 XpressMusic (S60 3rd Edition FP2, 240x320).

## Compatibility warning

This project uses Qt WebKit (QWebView). It requires a compatible Qt runtime and the Qt WebKit module on the phone. Having Qt installed alone does not prove that WebKit is installed.

The WebKit engine available for legacy Symbian devices is old. Current VK ID, Google, YouTube and other modern sites may fail because of JavaScript, TLS, certificates, codecs or browser checks. Modern-site compatibility and QR sign-in are not guaranteed.

## Build requirements

Use the matching legacy Qt for Symbian SDK and S60 3rd Edition FP2 toolchain. A generic GitHub-hosted runner does not include the proprietary Symbian SDK or device signing certificates, so a valid SIS/SISX cannot be claimed yet. Never upload a personal signing private key or certificate to this repository.

## Status

Initial source setup only. Not compiled or tested on a Nokia 5730. No SIS/SISX installer is included yet.
