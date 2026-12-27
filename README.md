# Poshan Photo Print (पोषण फोटो प्रिंट) 📸📄

Android application designed for Anganwadi workers, Poshan Abhiyaan staff, and community supervisors. Automatically extracts GPS Map Camera timestamps, sorts photos in ascending order, and generates compact, print-ready A4 reports.

[![Download Latest APK](https://img.shields.io/badge/Download-Latest_APK-00668b?style=for-the-badge&logo=android)](https://yashwantmandal26.github.io/PoshanPhotoPrint/)

👉 **Direct Download & Web Page**: [https://yashwantmandal26.github.io/PoshanPhotoPrint/](https://yashwantmandal26.github.io/PoshanPhotoPrint/)

---

## Key Highlights

- **📅 Automatic GPS & EXIF Date Extraction**: Reads GPS banner stamps with zero network connection.
- **⚡ Super Smooth & Jitter-Free UI**: Built with Jetpack Compose, featuring spring-physics pinch-to-zoom, fluid drag-and-drop reordering, and tactile haptic feedback.
- **📐 Flexible A4 Layout Presets**: Grid, Compact, Left, Center, and Right formatting options.
- **✂️ Full-Screen Photo Viewer & Precise Cropping**: Double-tap zoom, report-only date correction, and Smart Auto-Cropping.
- **🚀 One-Tap Sharing & Printing**:
  - **Compressed** limits the full PDF to 2 MB.
  - **Original**: 300 DPI high-definition PDF spooling.
- **Local processing** keeps photos and OCR on the device. The app contacts GitHub to check for updates and downloads them only on request.

---

## Download

Grab the latest Android APK directly from the [GitHub Releases](https://github.com/yashwantmandal26/PoshanPhotoPrint/releases/latest) page or open [https://yashwantmandal26.github.io/PoshanPhotoPrint/](https://yashwantmandal26.github.io/PoshanPhotoPrint/).

## Publishing an Android update

Version 2.3 introduces update checks. Earlier installations need a one-time manual APK update.
Keep the original signing key backed up securely outside Git. The current compact variant
uses the existing Android debug signing identity for compatibility. Never commit the keystore.

1. Increase versionCode and versionName in app/build.gradle.kts. Use numeric dotted versions.
2. Run `.\gradlew.bat :app:testDebugUnitTest :app:assembleCompact` on the original signing machine.
3. Run `python tools/prepare_update.py --latest` before publishing. It downloads the previous universal APK
   from GitHub and prepares the new APK, update.json and a patch under build/release-VERSION.
   Additional signed APK paths may be passed for users skipping versions.
4. Verify the APK signature and test an upgrade. Publish all files referenced by update.json
   together with update.json as a stable GitHub Release tagged vVERSION, marked latest.
   Keep the asset name PoshanPhotoPrint.apk and never replace an already published version.
   The download site and app both follow the latest release automatically.

The app matches installed APK bytes by SHA-256. It reconstructs a signed APK from
unchanged ZIP data and downloaded bytes, checks its digest, package, version and signer,
then opens Android's installer for confirmation. Devices without a matching patch are
offered the full APK. The app continues to work without network access.
