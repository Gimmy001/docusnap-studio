# DocuSnap Studio

A fast, lightweight (`<40 MB`), 100% free, privacy-first **All-in-One Document, ID Card Print, Passport Photo & PDF Super-App** built with **Kotlin & Jetpack Compose**.

> 🔒 **100% On-Device Privacy • Zero Server Uploads** — This app does not even request `android.permission.INTERNET`. Your Aadhaar cards, PAN, passport photos, signatures, and bank PDFs stay strictly on your phone.

## Phase 1 (25 Working On-Device Tools)

### 1. ID & Print Studio
1. **ID Card A4 Print Layout** — Front & back crop to standard `85.6 × 54 mm` card aspect ratio, 1–4 copies with dashed cut lines on A4 PDF.
2. **e-Aadhaar Smart Bottom-Card Slicer** — Slice bottom card area from unlocked PDF/image and arrange cleanly on A4.
3. **Old Xerox / Document Cleaner** — High-contrast B&W enhancement for faded papers.

### 2. Passport Photo & Form Studio
4. **Passport Photo Maker + Background Changer** — On-device Google Play Services ML Kit Subject Segmentation background removal, White/Sky Blue/Royal Blue/Red solid fill, Indian `3.5×4.5cm` & stamp presets, and `6/8/12/24` copy A4/4×6 print sheets.
5. **Sarkari Form Photo + Signature Combiner** — Vertical merge & auto-compress to `20–50 KB`.
6. **Exact KB Image Resizer** — Target exact file size (`20 KB`, `50 KB`, `100 KB`, or custom).

### 3. Complete iLovePDF Suite (Native `PdfRenderer`/`PdfDocument` + `pdfbox-android`)
7. **PDF Unlock** (remove e-Aadhaar / bank passwords)
8. **Protect PDF** (128-bit password encryption)
9. **Merge PDFs**
10. **Split / Extract Pages**
11. **Compress PDF**
12. **Image to PDF**
13. **PDF to HD Images** (PNG/JPG)
14. **Rotate & Reorder PDF Pages**
15. **Watermark & Page Numbers**
16. **Live E-Signature Pad & Stamp on PDF**
17. **Redact / Mask Sensitive Info** (e.g., Masked Aadhaar)
18. **Built-in Fast PDF Reader**

### 4. Smart Image & Quick Utilities
19. **Image Format Converter** (JPG/PNG/WebP)
20. **EXIF Metadata Stripper** (remove GPS/camera metadata)
21. **Batch Image Compressor**
22. **Crop & Rotate Image**
23. **QR Code & Barcode Generator** (QR, Code128, EAN-13 via ZXing)
24. **Live QR/Barcode Scanner** (CameraX + ML Kit)
25. **Quick PDF Receipt / Invoice Maker**

## Architecture
- **Scalable `ToolRegistry`** — Data-driven registry ready to plug in 75+ Phase 2 & 3 Jellykit-style Text, Image, Barcode, Unit & Finance tools with zero refactoring.
- **Royal Indigo & Pearl Glass UI** with **Deep Midnight Indigo Dark Mode** toggle persisted via DataStore.
- **Smart Usage Tracker** — Automatically tracks and displays your top 6 frequently used & recent tools.
- **3-Tab Navigation**: `Studio Home`, `My Files`, `Privacy & Info`.

## Automated APK Builds
Every push to `main` triggers `.github/workflows/build.yml`, which compiles the debug APK using JDK 17 & Gradle 8.7 and uploads `DocuSnap-Studio-Debug-APK` as a GitHub Actions artifact.