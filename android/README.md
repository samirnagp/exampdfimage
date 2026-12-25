# EasyPDF — Android Studio Project (Kotlin + Jetpack Compose)

This folder (`android/`) is a complete, standalone native Android project matching the EasyPDF design.

## How to open & sync in Android Studio

1. Open **Android Studio** (Ladybug / 2024.2 or newer recommended).
2. Click **Open** and select this **`android/`** folder (not the outer web root).
3. Wait for **Gradle Sync** to finish (Gradle `8.9`, AGP `8.7.3`, Kotlin `2.0.21`, Compile SDK `35`, Min SDK `24`).
4. Choose an emulator or plug in an Android phone and press **Run**.

## Included features

- **Exam Home** (`ExamHomeScreen.kt`): EasyPDF logo, `On-device` badge, Light/Dark theme toggle, three orange exam buttons (`IBPS`, `UPSC`, `SSC`), and bottom navigation bar.
- **Upload & Resize** (`ExamUploadScreen.kt`):
  - **Camera Scan** (`TakePicture` via `FileProvider`) & **Gallery Picker** (`PickVisualMedia`) with EXIF auto-rotation.
  - **Visual Interactive Crop Box** (`VisualCropBox.kt`): corner handles, move gesture, rule-of-thirds grid, exam aspect-ratio lock, and **Auto-fit** signature ink detection.
  - **Auto Background Cleanup** (`ImageProcessor.kt`): illumination-normalized shadow removal & paper whitening for signatures, gentle studio background brightening for photos, plus progressive sharp downscaling.
  - Name & date strip option, custom pixel & KB limits, binary-search JPEG compression with compliant minimum-KB padding, and single/combined A4 PDF generation.
- **Downloads** (`DownloadsScreen.kt`): Local history saved on-device, exam filter, export directly to `Downloads/EasyPDF` via scoped `MediaStore`, PDF export, and Android Share Sheet.
- **Light & Dark Theme** (`EasyPdfTheme.kt`): Persisted theme toggle matching both Stitch light and dark color palettes.
