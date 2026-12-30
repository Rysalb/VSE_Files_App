# VSE Files

**View · Scan · Edit. Studio dokumen offline ringan untuk Android.**  
**View · Scan · Edit. Lightweight offline document studio for Android.**

[![Version](https://img.shields.io/badge/version-1.3.2-B83222)](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.3.2)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-141518)](https://developer.android.com)
[![APK](https://img.shields.io/badge/Release%20APK-9.19%20MB-2D6A4F)](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.3.2)
[![Offline](https://img.shields.io/badge/processing-on--device-1D4ED8)](#privasi--izin)

[Bahasa Indonesia](#bahasa-indonesia) · [English](#english) · [Download v1.3.2](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.3.2)

---

## Screenshot preview

| Beranda Hub (Terang · EN) | Semua Alat (Terang · EN) | Keamanan, OCR & Privasi (EN) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home-light-en.png" width="220" alt="Home Hub Light Mode" /> | <img src="docs/screenshots/tools-hub-light.png" width="220" alt="All Tools Light Mode" /> | <img src="docs/screenshots/tools-hub-ocr-dark-id.png" width="220" alt="All Tools Security OCR and Privacy" /> |

| Pengaturan (Pemindai & PDF) | PowerPoint WYSIWYG (.pptx) | Studio PDF & Konversi |
| :---: | :---: | :---: |
| <img src="docs/screenshots/settings-light-en.png" width="220" alt="Settings Screen" /> | <img src="docs/screenshots/pptx-wysiwyg.png" width="220" alt="PowerPoint WYSIWYG Viewer" /> | <img src="docs/screenshots/tools-convert-dark.png" width="220" alt="PDF and Convert Studio" /> |

---

## Bahasa Indonesia

**VSE Files** (*View, Scan, Edit*) adalah aplikasi Android native berbasis **Kotlin + Jetpack Compose** dalam satu APK berukuran **9.19 MB** (R8 Release, bertanda tangan) dengan desain editorial **Warm Paper / Obsidian**, navigasi bawah 4 tab + tombol **Scan** tengah, **Katalog Semua Alat 30 utility dengan pencarian, filter kategori & ikon dokumen berlapis**, **OCR ringan Play Services** (**Ekstrak Teks** & **PDF Bisa Dicari**), **Pindai KTP / ID 2 sisi → 1 A4**, **Pemindai QR/Barcode**, Tempat Sampah 30 hari atomik, **PDF → Excel & Buat PDF Kosong**, pembaca imersif (**Terang / Sepia / Nyaman / Abu / Malam**, **Scroll / Geser**, **Bookmark**, **Daftar Isi TOC**, **Baca dengan Suara TTS**, **Scrubber**), serta editor **PDF** dan **Word**.

Seluruh parser OOXML/OLE2/PDF, koreksi perspektif homografi, filter dokumen, evaluator rumus spreadsheet, dan konverter file berjalan **100% di perangkat**. Modul AI Google ML Kit diunduh satu kali oleh Google Play Services (tidak memerlukan akun atau unggah dokumen).

### Fitur Utama

- **Pemindai Dokumen (Scan ke PDF)**
  - **Mode Ganda (Hybrid):** Default memakai **Google ML Kit Document Scanner (`16.0.0` stable)** (`SCANNER_MODE_FULL`) dengan deteksi tepi berbasis AI, perata halaman melengkung, pembersihan bayangan/jari, dan ekspor PDF/JPEG langsung ke brankas.
  - **Fallback Offline Klasik (CameraX):** Otomatis dipakai bila perangkat tanpa Google Play Services / RAM < 1.7 GB (juga dapat dipilih manual di **Pengaturan**), dilengkapi deteksi tepi otomatis (`180px`, bingkai *cyan*, EMA smoothing, potret otomatis).
  - Penyesuaian 4 sudut perspektif (*drag handles*), putar 90°, pengatur kecerahan & kontras, susun ulang/hapus halaman, dan ekspor ke PDF multi-halaman.
  - Empat preset filter: **Asli**, **Ajaib (Magic Color)** dengan kurva Hermite halus agar gradasi tidak pecah, **Abu-abu (Grayscale)**, dan **Hitam/Putih (Crisp B&W)**.
- **Pembaca Universal & Pencarian Teks Dalam Dokumen**
  - **Pencarian teks & Salin Teks PDF** (didukung **Apache PDFBox-Android** dengan dekode penuh `/ToUnicode` CMap & `Identity-H`): cari kata lintas halaman + cuplikan hasil + lompat otomatis, dan mode **Salin Teks** (*Select & Copy*) per halaman atau seluruh dokumen.
  - **PDF**: render native `PdfRenderer`, zoom/pan, lompat halaman (`< 1 / N >`).
  - **Word** (`DOCX`, `DOC`, `RTF`): judul serif, teks tebal/miring/garis bawah, daftar poin & bernomor, tabel, dan gambar tersemat dalam tampilan lembar kertas utuh.
  - **Excel & Spreadsheet** (`XLSX`, `XLS`, `CSV`, `TSV`): tab banyak lembar, header baris/kolom sticky, gulir 2D, pencarian dalam lembar dengan penyorotan sel.
  - **PowerPoint** (`PPTX`, `PPT`): kanvas slide WYSIWYG akurat dengan pewarisan latar/placeholder `slideMaster` & `slideLayout`, transformasi grup `<p:grpSp>`, skala fisik `pt → sp` presisi, tabel, pinch-to-zoom (`1×–4×`), geser slide (`HorizontalPager`), dan catatan pembicara bersih tanpa token `<#>`.
  - **Teks & Kode** (`MD`, `HTML`, `JSON`, `XML`, `TXT`, kode sumber): mode terformat & sumber dengan nomor baris monospace.
  - **Gambar** (`PNG`, `JPG`, `WEBP`, `BMP`, `GIF`): pratinjau zoom + metadata EXIF & dimensi.
  - **Arsip** (`ZIP`, `JAR`, `APK`, `EPUB`): jelajah pohon file dan ketuk entri untuk pratinjau langsung (dilindungi batas anti ZIP-bomb).
  - **File Biner Tak Dikenal**: ringkasan tanda format, string UTF-8/UTF-16 terbaca, serta inspektor **Hex & ASCII**.
- **Editor Dokumen Lengkap (Ala WordCraft & PdfCraft)**
  - **Rekomendasi Mode Landscape:** banner saran + tombol putar 1-ketuk di dalam editor untuk ruang kerja yang lebih lega di smartphone (otomatis kembali normal saat keluar editor).
  - **Word (`DOCX`/`RTF` — ala WordCraft):** pita tab **Beranda | Sisipkan | Navigasi | Cari | Tata Letak | Lacak | Merge**, galeri gaya (`Teks`, `H1`, `H2`, `H3`, `• Poin`, `1. Daftar`), **Bold/Italic/Underline/Warna per rentang teks terpilih (*rich spans*)**, ukuran font (`A−`/`A+`), indentasi, **Header & Footer** + nomor halaman otomatis, **Catatan Kaki (Footnotes)**, **Lacak Perubahan (Track Changes)** (`<w:ins>`/`<w:del>` + Terima/Tolak), **Mail Merge** (`{{placeholder}}` dari CSV/TSV/XLSX ke 1 DOCX atau ZIP banyak DOCX), **pengaturan wrap gambar** (`Inline` / `Square` / `Top/Bottom`, posisi `L/C/R`, lebar `50%/75%/100%`), duplikat blok, **Cari & Ganti Semua**, **Undo/Redo**, serta penghitung kata & karakter langsung.
  - **PDF (ala PdfCraft):** tab **Halaman | Stempel | Tanda Tangan | Overlay | Redaksi | Formulir | Komentar | Kunci**, grid kartu halaman 2/3 kolom responsif (putar / putar semua 90°, duplikat, tambah halaman kosong, urutkan, hapus), penomoran halaman otomatis (`1 / N`), stempel teks & *watermark* diagonal vektor, kanvas tanda tangan jari (PNG transparan), **Overlay Teks Koordinat Bebas** (tutup latar & timpa teks vektor), **Redaksi Permanen** (*flatten* halaman ke gambar agar teks rahasia terhapus permanen), **Formulir AcroForm Interaktif**, **Komentar Berutas (`/IRT`)**, **Enkripsi / Dekripsi Password AES-128** (termasuk buka kunci PDF langsung dari pembaca), dan **Undo/Redo**.
  - Edit `XLSX`/`CSV`/`TSV`: ubah sel dan rumus langsung (`SUM`, `AVERAGE`, `MIN`, `MAX`, `COUNT`, `IF`), tambah/hapus baris dan kolom. Mendukung referensi antar-sheet bertanda kutip seperti `='Q4 Budget'!A1+5`.
  - Edit `PPTX` (ubah isi slide, catatan pembicara, tambah/hapus slide).
  - Edit file teks/kode/Markdown dengan penyisipan cepat di posisi kursor.
- **Konversi, Gabung, Pisah & Kompres PDF**
  - Konversi offline antar-format (tanpa opsi konversi ke format yang sama).
- Gabung PDF hingga 25 file PDF (maks. 500 total halaman) dengan pengurutan ulang dan salinan struktural berbasis objek PDF.
  - **Pisah Halaman**: ekstrak rentang fleksibel (contoh: `1-3, 5, 8-7`).
  - **Perkecil PDF**: kompresi ulang halaman ke JPEG (`55% Terkecil`, `72% Seimbang`, `85% Tajam`) lengkap dengan pembacaan selisih ukuran sebelum/sesudah.
- **Brankas Dokumen, Pengaturan & UI Editorial**
  - Halaman **Pengaturan** lengkap untuk **Pemindai & Alat PDF**: pilihan mesin pemindai (**AI ML Kit** vs **Offline CameraX**), filter pindai bawaan, deteksi tepi otomatis, potret otomatis saat terkunci, garis kisi kamera, awalan nama file scan, ukuran kertas PDF (`A4`/`Letter`/`Legal`/`Fit`), kompresi bawaan (`55%`/`72%`/`85%`), resolusi ekspor (`150`/`220`/`300 DPI`), buka hasil otomatis, tampilkan catatan PPTX, bersihkan cache sementara, dan reset bawaan.
  - Tema **Kertas Hangat (Terang)** dan **Obsidian (Gelap)**, pergantian bahasa **ID / EN** instan.
  - **Seleksi Banyak File (Multi-Select):** tekan lama kartu file atau ketuk **Pilih** untuk memilih banyak dokumen sekaligus, pilih semua, lalu **Bagikan** (`ACTION_SEND_MULTIPLE`) atau **Hapus** secara langsung.
  - Pencarian cepat, filter kategori, favorit, ganti nama, hapus dengan dialog konfirmasi, bagikan via `FileProvider`, buka file eksternal (`ACTION_VIEW`), dan penjelajah folder perangkat (SAF).
  - Logo adaptif **VSE** (*View · Scan · Edit*).

### Matriks dukungan format dan konversi

| Sumber | Format Keluaran Konversi Offline |
| :--- | :--- |
| `PDF` | `DOCX`, `XLSX`, `IMG` (ZIP PNG), `TXT` |
| `DOCX`, `DOC`, `RTF` | `PDF`, `MD`, `HTML` (`DOC`/`RTF` juga ke `DOCX`) |
| `XLSX`, `XLS` | `PDF`, `CSV` (`XLS` juga ke `XLSX`) |
| `CSV`, `TSV` | `PDF`, `XLSX` (`TSV` juga ke `CSV`) |
| `PPTX`, `PPT` | `PDF` (`PPT` juga ke `PPTX`) |
| `MD` | `PDF`, `HTML`, `DOCX` |
| `HTML` | `PDF`, `MD`, `DOCX` |
| `JSON`, `XML`, `TXT` / Kode | `PDF`, `DOCX` |
| Gambar (`PNG`/`JPG`/`WEBP`/dll.) | `PDF`, `DOCX` |

### Unduh & Pasang (v1.3.2)

1. Buka halaman [Releases v1.3.2](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.3.2).
2. Unduh **`VSE-Files-v1.3.2-release.apk`** (`9.19 MB`, Android 8.0 / API 26 atau lebih baru).
3. Verifikasi checksum SHA-256 (opsional):
   ```powershell
   Get-FileHash .\VSE-Files-v1.3.2-release.apk -Algorithm SHA256
   ```
   ```text
   B7132B6FA593F72F01FBDB34F726990253C4520FDDBC1D323220A332FABACF89
   ```
4. Pasang langsung di smartphone (izinkan *Install unknown apps* bila diminta), atau lewat ADB:
   ```bash
   adb install -r VSE-Files-v1.3.2-release.apk
   ```

> **Catatan tanda tangan:** Rilis v1.3.2 ditandatangani menggunakan sertifikat pengujian lokal (*sideload certificate*) agar dapat langsung dipasang tanpa perlu menandatangani ulang. Untuk publikasi Play Store, tanda tangani ulang dengan keystore rilis pribadi Anda.

### Privasi & Izin

- **`CAMERA`**: dipakai hanya saat memindai dokumen.
- **`INTERNET` & `ACCESS_NETWORK_STATE`**: ditambahkan otomatis oleh SDK **Google Play Services ML Kit Document Scanner** untuk mengunduh modul AI satu kali. VSE Files sendiri **tidak pernah mengirim dokumen atau data ke server mana pun**.
- **Tanpa izin penyimpanan luas:** impor gambar, buka file, dan jelajah folder memakai Android Storage Access Framework (SAF) / pemilih file sistem.

### Batasan yang Diketahui

- Pembukaan PDF berpassword kini didukung langsung lewat dialog **Buka Kunci PDF** (AES-128). File dengan DRM proprietary tetap menampilkan pesan terkunci.
- Format biner lawas 97–2003 (`.doc`, `.xls`, `.ppt`) mengekstrak teks, tabel, dan slide terbaca secara terstruktur. Gaya kompleks penuh dapat dilihat lewat fallback inspektor biner.
- Kompresi PDF merasterisasi halaman ke JPEG sehingga cocok untuk hasil scan/gambar.
- Pemindaian & konversi tidak memakai OCR cloud online.

---

## English

**VSE Files** (*View, Scan, Edit*) is a native **Kotlin + Jetpack Compose** Android document studio shipped as a **`9.19 MB`** signed R8 release APK. It features VSE's signature **Warm Paper / Obsidian** editorial identity, a **4-tab bottom navigation hub with elevated center Scan FAB**, a **searchable 30-tool All Tools catalog with category chips & layered document-badge icons**, lightweight unbundled **Play Services OCR** (**Extract Text** & **Searchable PDF**), **2-sided ID Card → A4 PDF**, **QR/Barcode Scanner**, an **atomic 30-day Recycle Bin**, **PDF → Excel & Blank PDF maker**, an immersive reader (**Light / Sepia / Eye Care / Grey / Night**, **Scroll / Swipe**, **Bookmarks**, **PDF TOC**, **Read Aloud TTS**, **Page Scrubber**), and rich **PDF** & **Word** editors.

All OOXML/OLE2/PDF parsers, perspective homography math, image filters, spreadsheet formula evaluator, and converters run **100% on-device**. ML Kit's on-device scanner model is delivered once by Google Play Services (zero file uploads).

### Key Features

- **Document Scanner (Scan to PDF)**
  - **Hybrid Engine:** Defaults to **Google ML Kit Document Scanner (`16.0.0` stable)** (`SCANNER_MODE_FULL`) for AI edge detection, page flattening, shadow/finger cleanup, and instant multi-page PDF/JPEG output into the Vault.
  - **Classic Offline Fallback (CameraX):** Automatically invoked when Google Play Services or ≥1.7 GB RAM is unavailable (also selectable in **Settings**), with live `180px` step-edge detection, `FILL_CENTER` mapping, EMA corner smoothing, cyan locked border, and optional auto-capture countdown.
  - Interactive 4-corner perspective drag cropper, 90° rotation, brightness & contrast sliders, page reorder/delete, and multi-page PDF export.
  - Four presets: **Original**, **Magic Color** (smooth Hermite ramp without posterization artifacts), **Grayscale**, and **Crisp B&W**.
- **Universal Offline Viewer & In-Document Search**
  - **PDF text search & Select/Copy** (powered by **Apache PDFBox-Android** with full `/ToUnicode` CMap & `Identity-H` decoding): cross-page search with snippet preview & auto-jump, plus **Select Text** mode per page or full document.
  - **PDF**: native `PdfRenderer`, pinch-zoom/pan, and dark/light adaptive page-jump bar (`< 1 / N >`).
  - **Word** (`DOCX`, `DOC`, `RTF`): unified archival paper sheet with serif headings, bold/italic/underline runs, bullet/numbered lists, tables, and embedded images.
  - **Excel & Spreadsheets** (`XLSX`, `XLS`, `CSV`, `TSV`): multi-sheet tabs, sticky row/column headers, 2D scrolling, and in-sheet search highlight.
  - **PowerPoint** (`PPTX`, `PPT`): accurate WYSIWYG slide renderer with `slideMaster`/`slideLayout` background and placeholder inheritance, `<p:grpSp>` group transforms, exact physical `pt → sp` scaling, embedded tables, pinch-to-zoom (`1×–4×`), swipeable `HorizontalPager`, and clean speaker notes.
  - **Text & Code** (`MD`, `HTML`, `JSON`, `XML`, `TXT`, source code): formatted & source modes with monospace line numbers.
  - **Images** (`PNG`, `JPG`, `WEBP`, `BMP`, `GIF`): zoomable viewer plus EXIF & dimension metadata.
  - **Archives** (`ZIP`, `JAR`, `APK`, `EPUB`): directory browser with in-app entry preview and ZIP-bomb safety limits.
  - **Unknown Binaries**: format signature summary, readable UTF-8/UTF-16 strings, and **Hex & ASCII inspector**.
- **Rich Format-Native Editors (WordCraft & PdfCraft Inspired)**
  - **Landscape Edit Recommendation:** inline suggestion banner + one-tap orientation toggle inside document editors (automatically restores system orientation on exit).
  - **Word (`DOCX`/`RTF` — WordCraft-style):** **Home | Insert | Outline | Find | Layout | Track | Merge** ribbon, live Styles gallery (`Text`, `H1`, `H2`, `H3`, `• Bullet`, `1. List`), **Bold/Italic/Underline/Color per selected text range (*rich spans*)**, font size (`A−`/`A+`), indent controls, **Header & Footer** + auto page numbers, **Footnotes**, **Track Changes** (`<w:ins>`/`<w:del>` + Accept/Reject), **Mail Merge** (`{{placeholder}}` from CSV/TSV/XLSX to single DOCX or batch ZIP), **image wrap controls** (`Inline` / `Square` / `Top/Bottom`, `L/C/R` align, `50%/75%/100%`), duplicate block, **Find & Replace All**, **Undo/Redo**, and live word/character counter.
  - **PDF (PdfCraft-style):** **Pages | Stamp | Sign | Overlay | Redact | Forms | Notes | Lock** workbench, responsive 2/3-column page card table (rotate / rotate all 90°, duplicate, insert blank A4 page, reorder, delete), automatic page numbering (`1 / N`), vector text stamps & diagonal watermarks, finger-drawn signature pad (transparent PNG), **Free-Coordinate Cover-and-Replace Text Overlays**, **Permanent Redaction** (flattens redacted pages to pixels destroying underlying text), **Interactive AcroForm Filling**, **Threaded Comments (`/IRT`)**, **AES-128 Password Encrypt / Decrypt** (plus inline unlock prompt for locked PDFs), and **Undo/Redo**.
  - **Spreadsheets** (`XLSX`/`CSV`/`TSV`): live cell & formula evaluation (`SUM`, `AVERAGE`, `MIN`, `MAX`, `COUNT`, `IF`), cross-sheet quoted references (`='Q4 Budget'!A1+5`), and row/column add/remove.
  - **PowerPoint** (`PPTX`): edit slide text shapes, speaker notes, and add/delete slides.
  - **Markdown / Text / Code**: cursor-aware formatting snippets and clean save back to Vault.
  - **PDF**: rotate 90°, reorder, delete pages, and stamp text onto page 1.
- **Offline Convert, Merge, Split & Compress**
  - Convert between formats offline (self-conversions filtered out).
- Merge PDF: combine up to 25 PDFs (500 pages max) using structural PDF object composition.
  - **Split Pages**: extract custom page specs (e.g. `1-3, 5, 8-7`).
  - **Compress PDF**: re-encode pages to JPEG (`55% Smallest`, `72% Balanced`, `85% Sharper`) with before/after size comparison.
- **Document Vault, Settings & Archival UI**
  - Configurable **Settings** screen for **Scanner & PDF Tools**: scanner engine (**AI ML Kit** vs **Offline CameraX**), default scan filter, auto-edge default, auto-capture on lock, camera grid default, scan filename prefix, PDF page size (`A4`/`Letter`/`Legal`/`Fit`), default compression quality (`55%`/`72%`/`85%`), export DPI (`150`/`220`/`300`), auto-open tool output, show PowerPoint notes default, clear temporary cache, and reset preferences.
  - Warm Paper (Light) and Obsidian (Dark) themes, instant **EN / ID** toggle.
  - **Multi-Select Actions:** long-press any document card or tap **Select** to pick multiple files, select all, then **Share** (`ACTION_SEND_MULTIPLE`) or **Delete** in one action.
  - Search, category filters, starred favorites, rename, delete confirmation dialog, `FileProvider` sharing, external `ACTION_VIEW` support, and SAF Device Folder browser.
  - Custom adaptive **VSE** (*View · Scan · Edit*) launcher logo.

### Conversion Matrix

| Source | Offline Output Targets |
| :--- | :--- |
| `PDF` | `DOCX`, `XLSX`, `IMG` (PNG ZIP), `TXT` |
| `DOCX`, `DOC`, `RTF` | `PDF`, `MD`, `HTML` (`DOC`/`RTF` also to `DOCX`) |
| `XLSX`, `XLS` | `PDF`, `CSV` (`XLS` also to `XLSX`) |
| `CSV`, `TSV` | `PDF`, `XLSX` (`TSV` also to `CSV`) |
| `PPTX`, `PPT` | `PDF` (`PPT` also to `PPTX`) |
| `MD` | `PDF`, `HTML`, `DOCX` |
| `HTML` | `PDF`, `MD`, `DOCX` |
| `JSON`, `XML`, `TXT` / Code | `PDF`, `DOCX` |
| Images (`PNG`/`JPG`/`WEBP`/etc.) | `PDF`, `DOCX` |

### Download & Install (v1.3.2)

1. Open [Releases v1.3.2](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.3.2).
2. Download **`VSE-Files-v1.3.2-release.apk`** (`9.19 MB`, Android 8.0 / API 26+).
3. Verify the SHA-256 checksum (optional):
   ```text
   B7132B6FA593F72F01FBDB34F726990253C4520FDDBC1D323220A332FABACF89
   ```
4. Install directly on your Android device (allow *Install unknown apps* if prompted), or via ADB:
   ```bash
   adb install -r VSE-Files-v1.3.2-release.apk
   ```

> **Signing note:** The `v1.3.2` release APK is signed with a local sideload certificate for direct installation. Re-sign with your own release keystore before distributing on Google Play.

### Build from Source

**Requirements:**
- **JDK 17+** (Android Studio's bundled JBR 21 works on Windows)
- **Android SDK** Platform 35 (`compileSdk 35`) and Build-Tools

#### Windows PowerShell

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease lintVitalRelease
```

#### macOS / Linux

```bash
export ANDROID_HOME="$HOME/Android/Sdk"

./gradlew testDebugUnitTest assembleDebug assembleRelease lintVitalRelease
```

**Build outputs & verified test counts:**
- Unit tests (`43` passed, `0` skipped, `0` failed): `app/build/test-results/testDebugUnitTest/` (`DesktopParityEngineTest`: 7, `DocumentToolsTest`: 8, `DomainPropertiesTest`: 3, `OfficeParserTest`: 17, `V130RegressionTest`: 6, `V132RegressionTest`: 2)
- Signed R8 Release APK (`9.19 MB`): `VSE-Files-v1.3.2-release.apk` (attached to GitHub Release)

### Project Structure

```text
app/src/main/java/com/vse/files/
  domain/      Pure Kotlin rules (ScanSessionReducer, QuadGeometry, ArchiveGuard, PdfToolsMath, PdfPageCoordMath, PdfOutlineRemapRules, TrashRetentionRules, OcrTextRules, FileTypeClassifier, MiniXmlPull)
  parser/      Pure Kotlin parsers & serializers (OoxmlParsers, Ole2LegacyExtractor, PdfObjectCodec, SpreadsheetEngine, DocumentSerializer, PdfTextExtractor, UniversalParsers, WordMailMergeEngine)
  scanner/     CameraX homography dewarp & tonal filters (ScanImageProcessor)
  converter/   Offline format conversion, OCR & PDF tools (PdfAndConvertEngine, PdfAdvancedEngine, OcrEngine)
  data/        Local Document Vault, atomic 30-day Recycle Bin, SAF bookmarks & settings repositories
  ui/          Jetpack Compose screens, custom VSE icons & adaptive logo, Paper/Obsidian themes, EN/ID strings
app/src/test/  JVM unit tests (43 tests across parsers, v1.3.x regressions, desktop-parity engines, formulas, tools, and domain invariants)
docs/          Verified UI screenshots for README
```

### Privacy & Permissions

- **`CAMERA`**: used strictly for document scanning.
- **`INTERNET` & `ACCESS_NETWORK_STATE`**: automatically merged by the **Google Play Services ML Kit Document Scanner** SDK so Play Services can download the on-device AI model once. VSE Files itself **never uploads documents or analytics**.
- **Zero broad storage permissions:** gallery imports, file opening, and folder browsing use Android's Storage Access Framework (SAF) / system picker.

### Honest Limits

- Password-protected PDFs (AES-128) can now be unlocked directly in the reader via the **Unlock PDF** prompt. Proprietary DRM files still show a locked notice.
- Legacy binary Office formats (`.doc`, `.xls`, `.ppt` 97–2003) extract structured text, tables, and slides cleanly. Complex legacy styling falls back to readable structure and binary inspection.
- PDF compression rasterizes pages to JPEG (best suited for scanned/photo PDFs).
- On-device **OCR** (`play-services-mlkit-text-recognition:19.0.1`) & **QR Scanner** (`play-services-code-scanner:16.1.0`) use unbundled Google Play Services modules downloaded once on first use, keeping the APK at `9.19 MB`.
