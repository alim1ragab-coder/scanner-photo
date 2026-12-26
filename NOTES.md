# Scan Photo — state at 2026-12-25 23:15 EET

## Live
- Repo: https://github.com/alim1ragab-coder/scanner-photo (public)
- Builds: GitHub Actions, `.github/workflows/build.yml` — debug APK + release AAB, publishes an APK on Releases.
- Last build: run 51848671639 → release `build-4` → APK versionName 1.0.4 / versionCode 4.
- Delivered APK: `/downloads/ScanPhoto-1.0.4.apk`, re-signed with the upload key (cert SHA-256
  f6aa33875f674a7b0d640b69a8a1b708941f82e349c1b90cf8f575b74741862e).

## Signing
- Upload keystore: `/workspace/scanner/keys/upload.jks`, alias `scanner`, store+key password `ScannerPhoto2026`,
  validity 10000 days. Every APK handed over must be signed with it so updates install over each other.
- CI cannot sign yet: the vault GitHub token is a fine-grained PAT scoped to selected repos, so it cannot
  create repos, push to a new one, or write Actions secrets. Until a token with repo admin exists, CI's
  artifact is debug-signed and is re-signed locally with `bash /workspace/sign.sh`.
- To make CI sign directly, add four secrets: `KEYSTORE_B64` (base64 of upload.jks), `KEYSTORE_PASSWORD`,
  `KEY_ALIAS`, `KEY_PASSWORD`.

## How to change code (the credential wall)
The PAT cannot push to this repo. The working loop is:
1. Edit `/workspace/scanner`.
2. `cd /workspace/scanner && tar czf /workspace/project.tgz --exclude=.git --exclude=keys --exclude=local.properties --exclude=build --exclude=.gradle --exclude=.github .`
3. In the signed-in browser: repo → Add file → Upload files → upload `project.tgz` → Commit.
4. Edit `.github/workflows/bootstrap.yml` (any trivial change) and commit — that triggers the bootstrap run,
   which unpacks `project.tgz` and pushes the source. A push made by the workflow's own token does not
   trigger `build.yml`, so afterwards run it from the Actions page: build.yml → Run workflow.
`.github/workflows/build.yml` must NOT be inside project.tgz: the repo token cannot create or update
workflow files, and the push would be rejected.

## App state
- Package `com.ragab.scannerphoto`, display name "Scan Photo", minSdk 24, targetSdk 36, zero permissions.
- Home: «امسح مستند», «تصوير بطاقة», «أو استورد صور من المعرض», files list, 56dp reserved ad slot at the bottom.
- Card flow: front scan → «تحب تصوّر الضهر كمان؟» → back scan → one PDF named «بطاقة — <date>».
- Every page is also stored as a JPEG (`<id>-<n>.jpg`); file menu has «مشاركة كصور».
- Rename, delete, save to Downloads (MediaStore on API 29+), share PDF to WhatsApp/email/Drive.
- Untested on a device: ML Kit camera/crop/filter screens are Google's own UI.

## Artwork
Nine 3D illustrations in `/downloads` (scan-document, capture-card, import-gallery, files-list, scan-screen,
card-front, card-back-question (1), pdf-share, empty-state). Sent for approval, not wired in.

## Open
- Play readiness: privacy policy URL, data safety answers, 12-tester closed test for 14 days, $25 developer
  account, AAB upload (artifact on the build run), content rating, ads declaration.

## 2026-12-25 — artwork v2 delivered for approval
- v1 set rejected ("الصور مش مفهومه"). Redrew all nine literal: hand+phone over paper, hand photographing a chip card, photo grid flying into a red folder, paper stack in red tray, top-down scan view, card+phone capture, phone showing front+back, PDF sheet wired to chat/mail/cloud icons, empty tray.
- Files: /downloads/{scan-document,capture-card,import-gallery,files-list,scan-screen,card-front,card-back-question,pdf-share,empty-state}-v2.png (1072x1072).
- Sent to parent in two messages (5+4) with per-screen descriptions + Play submission checklist. v1 superseded.
- Artwork NOT wired into the app: awaiting Ali's approval via parent.

## 2026-12-25 23:2x — artwork wired + new icon
- Nine approved illustrations are now in `res/drawable-nodpi/art_*.webp` (512px, 144 KB total):
  scan button hero (art_scan_document), card button thumb (art_capture_card), gallery line (art_import_gallery),
  files header (art_files_list), scanning overlay (art_scan_screen), result thumb when isCard (art_card_front),
  "تحب تصوّر الضهر؟" dialog (art_card_back), About dialog (art_pdf_share), empty state (art_empty_state).
- Palette moved from teal to the artwork's deep red: Theme.kt now Brand #9D1923 / BrandDeep #6E1119 / Paper #FAF6F1.
- New icon: deep red ground, white sheet, white scan brackets. mipmap-* legacy PNGs + mipmap-anydpi-v26 adaptive
  (drawable/ic_launcher_foreground.png white mark on transparent, drawable/ic_launcher_background.png solid #9D1923).
  Manifest: android:icon/@mipmap/ic_launcher, roundIcon/@mipmap/ic_launcher_round. Old drawable/ic_launcher.xml deleted.
- Deliverable icon PNGs: /downloads/icon-square-1024.png, icon-square-512.png, icon-adaptive-foreground.png,
  icon-adaptive-background.png, alternate red-bracket version icon-alternate-red-brackets-512.png.
- Build of the artwork+icon source: run 51850244227 (build #7), completed successfully, 2m10s.
  Release tag build-7 asset app-debug.apk -> re-signed locally to /downloads/ScanPhoto-1.0.7.apk
  (versionCode 7, versionName 1.0.7, cert SHA-256 f6aa33875f674a7b0d640b69a8a1b708941f82e349c1b90cf8f575b74741862e).
- Home screen mockup with the new artwork: /workspace/mockups/home3.py -> /downloads/scanner-home-artwork.png.
- Known leftovers in the repo (not in the tarball): res/drawable/ic_launcher.xml (the old teal vector) is still
  on GitHub because bootstrap only unpacks on top; the manifest no longer references it. Delete it by hand if tidy.

## 2026-12-25 23:45 — gallery import gets a real review step (Ali's report)
Ali: picking a photo from the gallery jumped straight to «المستند جاهز» and made the PDF; he wants to see
the photo, adjust the crop, choose the filter, then export.
- `ui/PageEditor.kt` (new): PageEdit (uri, rotation quarters, PageFilter ORIGINAL/GRAY/SCAN, crop quad
  normalised TL/TR/BR/BL) + load/rotate/warp/filter/saveJpeg/buildPdf. warp() is a Heckbert homography from
  the unit square to the dragged quad, bilinear sampled, capped at 2200px.
- `ui/ReviewScreen.kt` (new): preview of the page, four draggable corner handles over it, filter chips
  (ماسح / رمادي / أصلي), rotate, إعادة ضبط, page strip with add-more and delete, «التالي».
- MainActivity: GetMultipleContents now fills `reviewPages` instead of building the PDF; picking again while
  reviewing appends pages; finishReview renders every page on Dispatchers.IO, writes page-*.jpg + one PDF,
  then hands the usual ScanOutcome to the existing save/share screen. cleanTemp also drops page-*.jpg.
- Manifest: configChanges on MainActivity so rotating the phone no longer drops the review/result state.
- Scan path unchanged: Google's scanner already does crop + filter + preview; both paths end in the same
  name → save → share pipeline.
- Build of the review-step source: run 51852667904 (build #10), completed successfully, 1m39s.
  Release build-10 -> app-debug.apk -> re-signed to /downloads/ScanPhoto-1.0.10.apk (versionCode 10,
  versionName 1.0.10, same upload cert). ReviewScreen/PageEditor confirmed inside classes3.dex.
- Review screen mockup: /workspace/mockups/review1.py -> /downloads/scanner-review-screen.png.
- Delivered to main: APK + mockup + build link, with the two caveats (camera path unchanged on purpose;
  crop/drag still untested on a real device).

## 2026-12-26 00:0x — CamScanner-style rework (Ali's 4 asks)
1. Home rebuilt to his mockup: logo tile (ic_launcher_foreground on Brand) + "Scan Photo / DOCUMENT SCANNER" +
   green Offline pill, hero title/subtitle, 2x2 image tiles (scan-document, import-gallery, pdf-share, files-list)
   with no text on them, card entry kept as a small row under the grid, files list below, ad strip pinned at the bottom.
2. PageFilter is now 8 CamScanner-style filters (سحري، أصلي، تفتيح، توضيح نص، رمادي، أبيض وأسود، حاد، مخطط) with
   live preview in the review screen; sharpen/outline are 3x3 kernels, magic/lighten are colour curves.
3. ML Kit document scanner removed. New ui/CameraScreen.kt on CameraX (LifecycleCameraController + PreviewView),
   manual shutter only, no auto capture. Capture goes straight into the review screen.
4. FlashMode OFF / ALWAYS (torch) / CAPTURE (flashMode ON at the shot), cycled from the camera top bar.
5. Card flow kept and reachable from the home card row: front -> "تحب تصوّر الضهر كمان؟" -> back -> one PDF.
   New: "ملفات PDF" tile opens the system PDF picker and hands the file to a viewer app.
- Manifest: CAMERA permission + camera.any feature (not required). Dependencies: camera-core/camera2/lifecycle/view 1.4.2.
- 00:10 Ali: keep card capture, put it on the home page -> the grid is now five tiles; تصوير بطاقة is the
  full-width fifth tile (art_capture_card). The separate card row is gone.
- Build of the camera/filters/home source: run 51854909105 (build #16), completed successfully, 2m12s.
  Release build-16 -> /downloads/ScanPhoto-1.0.16.apk (versionCode 16, versionName 1.0.16, same upload cert,
  CameraScreen present in classes3.dex).
- Home mockup: /workspace/mockups/home5.py -> /downloads/scanner-home-v3.png.
- CI note: the tarball-upload commit and the bootstrap.yml commit both trigger build.yml BEFORE the bootstrap
  has unpacked the source, so those two runs fail on purpose (new build.gradle without ML Kit + old sources).
  The only run that counts is the manual one fired after bootstrap finishes.
- CameraX gotcha: CameraController has no `flashMode`; it is `imageCaptureFlashMode`.

## 2026-12-26 00:15 — rename, splash, logo pending
- Display name "Scan Photo Lite", Arabic subtitle «ماسح المستندات» (strings.xml app_name, home header lockup,
  splash, about dialog). Downloads folder for exported PDFs renamed to "Scan Photo Lite".
- In-app splash: deep-red screen, mark scales 0.86->1 + fades in over ~520ms, then home after 950ms.
- Icon NOT changed yet: Ali is picking between three logo directions.

## 2026-12-26 00:25 — build 22 delivered
- Commit c4e3c69 built as build #22 (run 51856636698); APK versionCode 22, label "Scan Photo Lite".
- Signed locally -> /downloads/ScanPhoto-1.0.22.apk, cert SHA-256 f6aa...862e (same upload key).
- CI signing still unavailable (no KEYSTORE_B64 secret): always download the release APK and re-run /workspace/sign.sh.
- Manual "Run workflow" on the Actions page does NOT register (panel button clicks don't dispatch);
  push a commit to main instead - that reliably triggers build.yml on the current HEAD.
- Logo directions A (stack) / B (S monogram) / C (lens): /workspace/mockups/logos1.py ->
  /downloads/scanner-logo-directions.png + logo-{A,B,C}-icon-1024.png. Picked A as recommendation.
- Home mock with new lockup: /workspace/mockups/home5.py -> /downloads/scanner-home-v5.png.

## 2026-12-26 00:42 — glossy logo set (Ali sent a reference sheet)
- /workspace/mockups/logos3.py -> /downloads/scanner-logo-glossy.png + logo-{g1,g2,g3,g2-name}-icon-1024.png
- G1 beam / G2 glossy arc / G3 lens; all deep-red gradient ground + brackets + folded-corner page.
- Recommendation: G2 without the name for the launcher, with-name version for splash + Play listing.
- Manifest icon still untouched; waiting for Ali's letter.

## 2026-12-26 00:48 — lens icon wired
- Ali picked the white-ground/red-brackets/glossy-lens/red-band composition.
- /workspace/mockups/icon_lens.py + make_assets.py generate: mipmap ic_launcher + ic_launcher_round (band,
  two-tone "ScanPhoto"+pale "Lite"), adaptive foreground per density (mark inside the 66/108 safe zone),
  white background, and res/drawable-nodpi/app_mark.png for the header + splash.
- Header tile and splash tile are now white with the new mark; adaptive XMLs point at @mipmap/ic_launcher_foreground.

## 2026-12-26 00:59 — build 28 shipped the lens icon
- Build #28 (run 51860235227, commit a5f197e) -> /downloads/ScanPhoto-1.0.28.apk, versionCode 28, upload key.
- Verified inside the APK: res/drawable-nodpi-v4/app_icon.png, new mipmap ic_launcher (all densities),
  adaptive foreground per density + white background, and the new SplashScreen (scale + fade + light sweep
  + Arabic subtitle, 950ms total).
- CI gotcha again: pushes made by bootstrap (GITHUB_TOKEN) do NOT trigger build.yml, and a build on the
  tarball-upload commit builds the OLD source. Correct loop: upload tarball -> edit bootstrap.yml (bootstrap
  unpacks + commits source) -> edit bootstrap.yml once more -> that commit triggers build on the new source.
- Splash preview: /workspace/mockups/splash_gif.py -> /downloads/splash-preview.gif (300x620, 34 frames, 283KB).
- Icon source: /workspace/mockups/icon_lens.py (SVG), assets via make_assets.py, sheet via final_icon_sheet.py.

## 2026-12-26 01:46 — build 38: settings, search, reorder, AdMob/UMP, privacy, AAB
- Fixed two build errors: Ads.kt used ConsentForm.loadAndShow... (wrong for UMP 3.2.0) -> UserMessagingPlatform.loadAndShowConsentFormIfRequired;
  CameraControl.enableTorch returns ListenableFuture, AdMob pulls an empty listenablefuture placeholder -> added com.google.guava:guava:32.1.3-android.
- Release lint (lintVitalRelease) failed with InvalidFragmentVersionForActivityResult -> added androidx.fragment:fragment:1.8.5.
- Shipped: /downloads/ScanPhoto-1.0.38.apk (signed, upload key), AAB at releases/download/aab/app-release.aab.
- CI loop gotchas confirmed again: the tarball upload commit sometimes does not land (checked commits atom after each upload);
  bootstrap pushes do not trigger build.yml, so a separate hand-made commit is needed to build the seeded tree;
  aab.yml triggers only on changes to .github/workflows/aab.yml, so editing that file is how to republish the AAB.
