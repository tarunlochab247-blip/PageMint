# PageMint 2.0

An offline Android scanner for combining photos of notes, receipts and documents into one PDF. Requires Android 8.0 or later.

<p>
  <img src="docs/home.png" width="205" alt="PageMint home screen with camera and import buttons">
  <img src="docs/review.png" width="205" alt="Review showing two scanned pages and edit controls">
  <img src="docs/night.png" width="205" alt="Dark theme with the scan and import shortcuts">
  <img src="docs/recent.png" width="205" alt="Recent PDF list with sample names and the search button">
</p>

[Open an example PDF exported by the app](docs/PageMint-Sample.pdf)

## Scan a document

1. Tap **Scan now** and confirm the picture in your camera app. You can also select one or more pictures with **Import photos**.
2. Inspect the large preview. Swipe across the preview or tap a numbered thumbnail to switch pages. Tap the preview to zoom in.
3. Choose **Retake** to replace only the selected page. Cancelling preserves the previous picture. **Delete** asks for confirmation and leaves original gallery photos alone.
4. Use **Crop** to set the four corners. **Find edges** works best for light paper on a dark desk. Move the handles if needed, then tap **Apply**. You can also rotate the page or switch between color and high-contrast grayscale.
5. Use **Add page** for the next picture. The three-dot menu can reorder pages, replace a page from the gallery, restore the original view or discard the draft.
6. Tap **Save PDF**, choose a filename and tap **Save**. On Android 10 and newer, find it in **Files → Downloads → PageMint**. On Android 8 and 9, select a local folder in the save dialog.
7. Open or share a PDF from **Recent PDFs**. Opening a file requires a PDF viewer. Removing an entry from this list keeps the file in its folder.

Use the moon or sun in the header to switch themes. Search **Recent PDFs** by name after saving a file. Search only covers the 40 most recent entries saved by this installation.

Going back from review keeps one unfinished scan on the device. Saving the PDF clears its draft. Finish or discard the current draft before starting another document.

## Installation and builds

The signed **PageMint Preview** APK uses a separate application ID, `in.pagemint.scan.preview`. You can install it alongside PageMint. Drafts, preferences and history are separate. Both save exported PDFs to the same Downloads/PageMint folder on Android 10 and newer. To try the preview on Android, open its APK in Files. Keep the original app until you have exported any pending draft.

### Android Studio

Open the extracted PageMint folder, allow the Gradle sync to finish, choose an Android phone or emulator and click **Run**. Use JDK 17, the Android 36 platform and Android SDK Build Tools 35.0.0. The project includes Gradle Wrapper 8.11.1. The initial build downloads dependencies.

### Terminal on macOS or Linux

With the Android SDK set up, run these commands in the project folder.

```sh
bash tests/run.sh
bash gradlew assembleDebug lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use gradlew.bat. For your own distribution, use Android Studio's **Generate Signed Bundle or APK** and keep your signing key for future updates.

### GitHub

GitHub Actions runs the PDF checks and lint, compiles the device test and builds a debug APK and an unsigned release bundle. The emulator tests below run separately.

### Release files

The app targets Android 16 (API 36). Run `bash gradlew assemblePreview bundleRelease` to produce an unsigned preview APK and the Play bundle at `app/build/outputs/bundle/release/app-release.aab`. Sign the bundle with your upload key before submitting to Google Play. Keep all keys and passwords outside the repository. Read the [privacy policy](PRIVACY.md) or tap **Privacy policy** on the home screen.

## Data and output

- The app requests no internet, camera or broad storage permissions. It delegates capture to the installed camera app with a temporary file grant. The system document picker grants access to the selected images.
- Draft JPEGs and edit settings stay in app-private storage. Recent items store filenames, page counts, time and file references, up to 40 entries. Uninstalling removes drafts and the recent list.
- Exported PDFs are ordinary unencrypted local files. Any upload or sharing you initiate, or any separate sync offered by the camera, file provider or device, follows that service's settings.
- Photos are normalized for orientation and scaled for mobile memory use, up to 2400 pixels on the long edge. PDF generation streams JPEG images to A4 pages and picks portrait or landscape per photo. Pages contain images with no OCR text layer.
- The interface is designed for portrait phone use. The camera and file picker can look different across devices.

## Checks

The JVM test checks PDF offsets, image order, page orientation, decimal formatting and error handling. The Android integration test uses sample camera results and picker data. It checks theme switching, privacy access, swiping, draft recovery, search, retake, cancellation, deletion, rotation, the contrast filter, corner detection, local export and rendering via PdfRenderer.

Run the following on a **fresh Android 11 or later test emulator** with no prior PageMint drafts or recent files. This test writes a sample file in Downloads.

```sh
bash gradlew assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r in.pagemint.scan.test/in.pagemint.scan.ScannerChecks
```

Look for “All scanner checks passed.” For hardware testing, capture two real pages, cancel a retake, replace the second picture, try cropping, close and reopen the draft, and inspect the exported PDF in a viewer. Confirm that a cancelled camera capture leaves all previous pages unchanged.

## Code map

| File | Responsibility |
| --- | --- |
| MainActivity.java | Scan workflow, photo selection, review and export |
| Scans.java | Image normalization, rendering and saving |
| Page.java and History.java | Draft pages and recent file references |
| CaptureProvider.java | Temporary file access for the camera |
| CropView.java and ZoomView.java | Corner correction and close inspection |
| JpegPdf.java | Streaming PDF assembly |
| Screen.java and PaperArt.java | Interface components and artwork |
