# Scanner Photo — build notes (state at 2026-12-25 22:40 EET)

## What exists
- Source: `/workspace/scanner` (Gradle project, Kotlin + Compose, package `com.ragab.scannerphoto`)
  - `app/src/main/java/com/ragab/scannerphoto/MainActivity.kt` — ML Kit Document Scanner flow:
    document scan (PDF + JPEG), card flow (front JPEG, dialog, back JPEG, merged to one PDF)
  - `.../CardPdf.kt` — merges page JPEGs into an A4 PDF with android.graphics.pdf (no extra deps)
  - `.../ui/ScannerApp.kt` — home, files list, result screen, rename/delete/about dialogs
  - `.../ui/Theme.kt` — colours from the approved mockups, forces RTL
  - `.../data/ScanStore.kt` — JSON index in SharedPreferences + PDFs in filesDir/scans
  - `.../data/Exporter.kt` — MediaStore Downloads export (API 29+), share, open, name sanitising
- Keystore: `/workspace/scanner/keys/upload.jks` (alias `scanner`, store/key password `ScannerPhoto2026`,
  validity 10000 days). This is the upload key: keep it, every later APK must be signed with it.
- Mockups: `/workspace/mockups` (`build.py` = 6 screens, `home2.py` = final home) → PNGs in `/downloads`.
- Toolchain downloaded: `/workspace/tools/jdk17`, `/workspace/tools/gradle-8.13`, `/workspace/tools/sdk`
  (cmdline-tools + build-tools 35/36 + platform-tools). Platform 36 was extracted by hand and is
  NOT registered in the SDK metadata, so AGP tries to reinstall it into `platforms/android-36-2`.

## Not yet done in code
- Keep every captured page as a JPEG next to the PDF (so a file can be shared as images too) and add
  «مشاركة كصور» to the file menu. The final home mockup already promises this.
- Gallery import entry point (`ACTION_GET_CONTENT` / Photo Picker) for "import as a new document" and
  "add pages"; today gallery import only exists inside Google's scanner screen.
- CI workflow `.github/workflows/build.yml` + GitHub repo.

## Why there is no APK yet
- This box: 1 vCPU, ~2 GB RAM, and every bash call is capped at ~2 minutes.
- A first Gradle build of a Compose app needs: platform 36 registered, ~400 MB of Maven artifacts,
  then Kotlin+Compose compile. None of that fits in one 2-minute window, and a killed call kills Gradle.
- /workspace also hit its 1 GB budget mid-install and started returning I/O errors; old archives were
  deleted to recover. Keep `/workspace` lean.

## Fastest path to an APK
1. GitHub repo + Actions (needs the one-time GitHub verification code for the account, then
   `gh` works: create repo, push, set the keystore secrets, run the workflow). CI builds in one go.
2. Or a machine with >=4 GB RAM and no 2-minute command cap: `gradle :app:assembleDebug` with
   `JAVA_HOME=/workspace/tools/jdk17 ANDROID_HOME=/workspace/tools/sdk`.
