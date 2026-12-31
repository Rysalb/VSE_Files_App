# VSE Files

**View · Scan · Edit. Studio dokumen offline ringan untuk Android.**  
**View · Scan · Edit. Lightweight offline document studio for Android.**

[![Version](https://img.shields.io/badge/version-1.4.0-B83222)](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.4.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–35)-141518)](https://developer.android.com)
[![APK](https://img.shields.io/badge/Release%20APK-9.26%20MB-2D6A4F)](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.4.0)
[![Offline](https://img.shields.io/badge/processing-on--device-1D4ED8)](#privasi--izin)

[Bahasa Indonesia](#bahasa-indonesia) · [English](#english) · [Download v1.4.0](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.4.0)

---

## Screenshot preview

| Beranda Auto-Deteksi (EN) | Pembaca Spreadsheet Native Canvas | Zoom 100% & Hyperlink Excel |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home-light-en.png" width="220" alt="Home Auto-Detect Documents" /> | <img src="docs/screenshots/excel-reader.png" width="220" alt="Native Canvas Spreadsheet Reader Fit View" /> | <img src="docs/screenshots/excel-reader-zoom.png" width="220" alt="Spreadsheet Zoomed 100% View" /> |

| Pencarian & Menu Spreadsheet (`⋮`) | PowerPoint Dark Stage (.pptx) | Editor PDF & Tambah Teks Presisi |
| :---: | :---: | :---: |
| <img src="docs/screenshots/excel-reader-search.png" width="220" alt="Spreadsheet Search Highlight" /> | <img src="docs/screenshots/pptx-wysiwyg.png" width="220" alt="PowerPoint Presentation Stage" /> | <img src="docs/screenshots/pdf-add-text.png" width="220" alt="Precision Add Text PDF Editor" /> |

---

## Bahasa Indonesia

**VSE Files** (*View, Scan, Edit*) adalah aplikasi Android native berbasis **Kotlin + Jetpack Compose** dalam satu APK berukuran **9.26 MB** (R8 Release, selaras halaman 16 KB) dengan desain editorial **Warm Paper / Obsidian**, navigasi bawah 4 tab + tombol **Scan** tengah, **deteksi otomatis dokumen perangkat langsung di Beranda**, **pembaca Excel native Canvas berdesain autentik dengan pinch-zoom `20%–400%`**, **panggung presentasi PowerPoint gelap lengkap dengan filmstrip thumbnail live**, **menu aksi PDF lengkap (`⋮`) dengan cetak bawaan Android**, **Editor PDF 5-kategori + studio Tambah Teks Presisi**, katalog **Semua Alat** + OCR ringan Play Services, dan **Tempat Sampah 30 hari atomik**.

Seluruh parser OOXML/OLE2/PDF, koreksi perspektif homografi, filter dokumen, evaluator rumus spreadsheet, pencetakan PDF, dan konverter file berjalan **100% di perangkat**. Modul AI Google ML Kit diunduh satu kali oleh Google Play Services (tanpa akun atau unggah dokumen).

### Pembaruan Utama v1.4.0

- **Deteksi Dokumen Otomatis di Beranda:** Menampilkan file PDF, Word, Excel, PowerPoint, Markdown, HTML, dan teks dari penyimpanan perangkat langsung di layar awal lengkap dengan pencarian instan, tombol **Segarkan**, dan penghitung total — pemilih folder manual (SAF) tetap tersedia. File penyimpanan perangkat bisa dibuka langsung dan otomatis tersimpan ke Brankas agar bisa ditandai bintang, diganti nama, atau dipindah ke Tempat Sampah.
- **Pembaca Spreadsheet Native Canvas (`XLSX`/`XLS`/`CSV`/`TSV`):** Merender desain asli Excel secara akurat — warna sel (RGB/theme/indexed + tint HSL), border 2-pass (`thin`/`medium`/`thick`/`double`/`dashed`/`dotted`), sel gabungan (*merged cells*), lebar kolom & tinggi baris asli, *wrap text* (cache `StaticLayout` mipmap), hyperlink aktif (modal *Buka Tautan*), serta *freeze panes*. Mendukung **pinch-zoom sentuh `20%–400%` & pan 2D** berbasis *focal point* dengan filter `touchSlop`, ketuk ganda Fit ↔ `100%/200%`, auto-fit saat membuka jadwal lebar, header baris/kolom sticky yang menyesuaikan ukuran font saat zoom out, **mode memori sparse** untuk sheet `>25.000` sel, pencarian dengan highlight kuning (`500+`), bilah rumus, tab sheet bawah + menu `⋮` lengkap (**Tema gelap sheet** yang mempertahankan warna aksen jadwal, **Pas ke lebar**, **Reset 100%**, **Garis grid**, dan **Detail**).
- **Panggung PowerPoint Modern (`PPTX`/`PPT`):** Latar gelap `#111520` dengan kartu slide membulat, tombol layar penuh & catatan pembicara, kontrol bawah `< Sebelum | X / Y | Lanjut >`, **filmstrip thumbnail mini-slide horizontal live** dengan cache `LruCache` 24 MB asinkron, dukungan lebar kolom proporsional `<a:gridCol>` dan warna sel `<a:tcPr><a:solidFill>`, serta swipe & pinch-zoom tanpa konflik sentuhan.
- **Menu Aksi PDF Lengkap (`⋮`):** 4 ubin cepat (**Edit**, **Tanda**, **Bagikan**, **Cetak** via Android `PrintManager` asinkron dengan dukungan rentang halaman) serta daftar **Halaman**, **Daftar Isi**, **Baca dengan Suara (TTS)**, **Pengaturan Tampilan** (5 tema warna + Gulir/Geser), **Bookmark**, **Layar Penuh**, **Reset Zoom**, **Tampilkan/Sembunyikan Nomor Halaman**, **Buka dengan Aplikasi Lain**, **Simpan Salinan**, **Ganti Nama** atomik, dan **Konversi & Alat PDF**.
- **Editor PDF 5-Kategori + Tambah Teks Presisi:** Navigasi bawah **Edit | Anotasi | Tanda | Isi Form | Halaman** dengan sub-alat kontekstual dan *state* overlay terangkat lintas tab `Edit teks` & `Tambah teks`. Studio **Tambah Teks Presisi** dilengkapi zoom pratinjau `1× / 1.5× / 2×`, seret bebas tanpa *snap trap* dengan garis bantu tengah/margin merah-biru, handel ubah ukuran sudut, **D-pad geser halus `0.5%`**, **Tengah X**, **Salin**, **Hapus**, pembacaan koordinat `X / Y / W %` langsung, **Bold**, `A−/A+`, 4 warna tinta, dan latar Transparan/Putih.

### Fitur Inti Lainnya

- **Pemindai Dokumen (Hybrid):** Default memakai **Google ML Kit Document Scanner (`16.0.0`)** dengan fallback otomatis **CameraX** offline (deteksi tepi, koreksi perspektif 4-sudut, filter Asli / Ajaib / Abu-abu / Hitam-Putih, ekspor PDF multi-halaman).
- **Pembaca Universal & Pencarian Teks:** PDF (ekstraksi `/ToUnicode` CMap & `Identity-H` via Apache PDFBox), Word (`DOCX`/`DOC`/`RTF`), Excel, PowerPoint, Markdown/HTML/Kode, Gambar + EXIF, Arsip (`ZIP`/`JAR`/`APK`/`EPUB` dengan guard anti ZIP-bomb), serta inspektor **Hex & ASCII**.
- **Editor Word (`DOCX`/`RTF`), Excel, PowerPoint & Teks:** Pita tab ala WordCraft (**Beranda | Sisipkan | Navigasi | Cari | Tata Letak | Lacak | Merge**), *rich spans*, Header/Footer, Catatan Kaki, Lacak Perubahan (`<w:ins>`/`<w:del>`), Mail Merge CSV/TSV/XLSX ke 1 DOCX atau ZIP, serta rekomendasi mode *landscape* 1-ketuk.
- **Konversi, Gabung, Pisah, Kompres & OCR:** 30 utility di tab **Semua Alat** termasuk OCR ringan Play Services (**Ekstrak Teks** & **PDF Bisa Dicari**), **Pindai KTP 2 sisi → A4**, **QR/Barcode**, **Buat PDF Kosong**, gabung hingga 25 PDF (maks. 500 hal), pisah rentang halaman, kompresi JPEG, redaksi permanen, AcroForm, komentar berutas (`/IRT`), dan kunci AES-128.

### Matriks Dukungan Format & Konversi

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

### Unduh & Pasang (v1.4.0)

1. Buka halaman [Releases v1.4.0](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.4.0).
2. Unduh **`VSE-Files-v1.4.0-release.apk`** (`9.26 MB` / `9,713,809` byte, Android 8.0 / API 26+).
3. Verifikasi checksum SHA-256 (opsional):
   ```powershell
   Get-FileHash .\VSE-Files-v1.4.0-release.apk -Algorithm SHA256
   ```
   ```text
   E02197D5067DC2FA7A6ECFBFD3EDD8C5CBFDB53208BA185965ED755953054AB7
   ```
4. Pasang langsung di smartphone (izinkan *Install unknown apps* bila diminta), atau lewat ADB:
   ```bash
   adb install -r VSE-Files-v1.4.0-release.apk
   ```

> **Catatan tanda tangan:** Rilis `v1.4.0` ditandatangani menggunakan sertifikat pengujian lokal (`CN=Android Debug`) untuk pemasangan langsung (*sideload*). Untuk publikasi Google Play, tanda tangani ulang dengan keystore rilis pribadi Anda.

### Privasi & Izin

- **`CAMERA`**: dipakai hanya saat memindai dokumen.
- **`MANAGE_EXTERNAL_STORAGE` / `READ_EXTERNAL_STORAGE`**: opsional dan hanya dipakai untuk **mendeteksi otomatis dokumen PDF/Word/Excel/PPT/TXT** di penyimpanan perangkat agar langsung tampil di Beranda (Android 11–15 melalui *All Files Access*, Android 8–10 melalui izin baca penyimpanan). Seluruh pemindaian dan pengolahan berjalan **100% lokal tanpa mengunggah file**. Anda tetap dapat memakai pemilih file/folder SAF secara manual tanpa izin ini.
- **`INTERNET` & `ACCESS_NETWORK_STATE`**: ditambahkan otomatis oleh SDK **Google Play Services ML Kit** untuk mengunduh modul AI pemindai/OCR satu kali. VSE Files sendiri **tidak memiliki server, akun, iklan, atau analitik**.

### Batasan yang Diketahui

- Pembukaan PDF berpassword AES-128 didukung lewat dialog **Buka Kunci PDF**; file dengan DRM proprietary tetap terkunci.
- **Editor Sel Spreadsheet:** Menyimpan hasil edit sel di editor mobile akan menulis ulang file XLSX polos (warna, border, sel gabungan, tautan, dan *freeze pane* belum dipertahankan; peringatan tampil langsung di atas bilah rumus). Sheet `>25.000` sel dibuka dalam mode baca (*sparse*).
- `MANAGE_EXTERNAL_STORAGE` memerlukan persetujuan kebijakan Google Play jika aplikasi diterbitkan ke Play Store (normal untuk instalasi APK langsung).
- Format biner lawas 97–2003 (`.doc`, `.xls`, `.ppt`) mengekstrak teks, tabel, dan slide secara terstruktur dengan fallback inspektor biner.
- OCR (`play-services-mlkit-text-recognition:19.0.1`) dan QR (`play-services-code-scanner:16.1.0`) memerlukan Google Play Services saat pemakaian pertama.

---

## English

**VSE Files** (*View, Scan, Edit*) is a native **Kotlin + Jetpack Compose** Android document studio shipped as a **`9.26 MB`** (`9,713,809` B) signed, 16 KB page-aligned R8 release APK. It brings VSE's signature **Warm Paper / Obsidian** editorial identity together with **automatic device-document discovery on Home**, a **native-Canvas Excel/Spreadsheet viewer with `20%–400%` touch pinch-zoom**, a **dark-stage PowerPoint viewer with live mini-slide thumbnail filmstrip**, a **rich PDF reader actions sheet (`⋮`) with native Android printing**, and a **5-category PDF Editor featuring a precision `Add Text` studio**.

All OOXML/OLE2/PDF parsing, perspective homography, formula evaluation, printing, and conversions execute **100% on-device**. Google ML Kit scanner/OCR modules are downloaded once by Google Play Services (zero account or file uploads).

### What's New in v1.4.0

- **Home Auto-Detect Documents:** Discovers PDF, Word, Excel, PowerPoint, Markdown, HTML, and text files directly from device storage on the initial Home screen with instant search, **Refresh**, and document count badge — while keeping the manual SAF folder picker. Tapping a device file imports it smoothly into your local Vault for starring, renaming, and 30-day Recycle Bin management.
- **Native-Canvas Spreadsheet Viewer (`XLSX`/`XLS`/`CSV`/`TSV`):** Faithfully renders Excel workbook designs — cell fills (RGB/theme/indexed + HSL tint), 2-pass borders (`thin`/`medium`/`thick`/`double`/`dashed`/`dotted`), merged cells, explicit column widths & row heights, wrapped text (mipmapped `StaticLayout` cache), clickable hyperlinks (detail sheet with *Open Link*), and freeze panes. Features **`20%–400%` focal-point touch pinch-zoom & 2D panning** with `touchSlop` gating, double-tap Fit ↔ `100%/200%`, auto-fit on open for wide schedules, sticky headers with low-zoom font scaling, **sparse memory backing** for `>25,000`-cell sheets, search highlighting (`500+` cap), formula bar, bottom sheet tab bar, and a rich `⋮` Actions Sheet (**Dark sheet theme** preserving saturated schedule highlights, **Fit to width**, **Reset 100%**, **Gridlines**, and **Details**).
- **PowerPoint Dark Stage (`PPTX`/`PPT`):** `#111520` presentation stage with rounded slide cards, fullscreen & speaker notes toggles, `< Previous | X / Y | Next >` pill deck, **live horizontal mini-slide thumbnail filmstrip** backed by an async 24 MB `LruCache`, proportional `<a:gridCol>` column widths & `<a:tcPr><a:solidFill>` cell shading (ignoring border colors), and non-blocking single-finger swipe/scroll gestures at `1×`.
- **Rich PDF Reader Actions Sheet (`⋮`):** Quick tiles (**Edit**, **Sign**, **Share**, **Print** via async Android `PrintManager` supporting page ranges) plus **Pages**, **Contents**, **Read aloud (TTS)**, **View settings** (5 color themes + Scroll/Swipe), **Bookmarks**, **Fullscreen**, **Reset zoom**, **Show/Hide page number**, **Open with**, **Save Copy**, atomic **Rename**, and **Convert & PDF Tools**.
- **5-Category PDF Editor + Precision `Add Text`:** Bottom bar **Edit | Annotate | Sign | Fill out | Pages** with contextual sub-tool strips and hoisted overlay state preserved across `Edit text` & `Add text`. The precision `Add Text` studio offers `1× / 1.5× / 2×` preview zoom, drift-free drag snapping with live center/margin guides, a `22dp` corner resize handle, **`0.5%` D-pad nudge buttons**, **Center X**, **Dup**, **Del**, live `X / Y / W %` readout, **Bold**, `A−/A+`, 4 ink swatches, and Transparent/White background cover.

### Core Highlights

- **Hybrid Document Scanner:** **Google ML Kit Document Scanner (`16.0.0`)** with automatic **CameraX** offline fallback (edge detection, 4-corner perspective warp, Original / Magic Color / Grayscale / B&W filters, multi-page PDF export).
- **Universal Viewer & Search:** PDF (`/ToUnicode` CMap & `Identity-H` extraction via Apache PDFBox), Word (`DOCX`/`DOC`/`RTF`), Excel, PowerPoint, Markdown/HTML/Code, Images + EXIF, Archives (`ZIP`/`JAR`/`APK`/`EPUB` with ZIP-bomb guard), and **Hex & ASCII** inspector.
- **Word, Excel, PPTX & Text Editors:** WordCraft-inspired ribbon (**Home | Insert | Outline | Find | Layout | Track | Merge**), rich span formatting, headers/footers, footnotes, Track Changes (`<w:ins>`/`<w:del>`), Mail Merge (CSV/TSV/XLSX → single DOCX or ZIP), and 1-tap landscape editing tip.
- **Convert, Merge, Split, Compress & OCR:** 30-tool catalog including Play Services OCR (**Extract Text** & **Searchable PDF**), **2-sided ID Card → A4**, **QR/Barcode**, **Blank PDF maker**, merge up to 25 PDFs (500 pages), page-range split, JPEG compression, permanent redaction, AcroForm filling, threaded comments (`/IRT`), and AES-128 password lock/unlock.

### Download & Install (v1.4.0)

1. Open [Releases v1.4.0](https://github.com/Rysalb/VSE_Files_App/releases/tag/v1.4.0).
2. Download **`VSE-Files-v1.4.0-release.apk`** (`9.26 MB` / `9,713,809` B, Android 8.0 / API 26+).
3. Verify SHA-256 (optional):
   ```text
   E02197D5067DC2FA7A6ECFBFD3EDD8C5CBFDB53208BA185965ED755953054AB7
   ```
4. Install directly (allow *Install unknown apps* if prompted) or via ADB:
   ```bash
   adb install -r VSE-Files-v1.4.0-release.apk
   ```

> **Signing note:** `v1.4.0` is signed with a local sideload certificate (`CN=Android Debug`) for direct installation. Re-sign with your own release keystore before publishing to Google Play.

### Build from Source

```powershell
# Windows PowerShell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat testDebugUnitTest assembleRelease lintVitalRelease
```

**Verified outputs:**
- Unit tests: **`51` passed, `0` failed, `0` skipped** (`DesktopParityEngineTest`: 7, `DocumentToolsTest`: 8, `DomainPropertiesTest`: 3, `ExcelFidelityTest`: 4, `OfficeParserTest`: 17, `V130RegressionTest`: 6, `V132RegressionTest`: 2, `V140RegressionTest`: 4)
- Signed, 16 KB aligned R8 Release APK: **`VSE-Files-v1.4.0-release.apk`** (`9,713,809` B)

### Privacy & Permissions

- **`CAMERA`**: used solely for document scanning.
- **`MANAGE_EXTERNAL_STORAGE` / `READ_EXTERNAL_STORAGE`**: optional and used strictly to **auto-discover local PDF/Word/Excel/PPT/TXT files** on Home (`All Files Access` on Android 11–15; runtime read permission on Android 8–10). Processing stays **100% offline on-device**. Manual SAF file/folder picking works without granting this permission.
- **`INTERNET` & `ACCESS_NETWORK_STATE`**: merged by Google Play Services ML Kit SDKs to fetch the on-device scanner/OCR model once. VSE Files itself has **no backend, accounts, ads, or telemetry**.

### Honest Limits

- AES-128 password-protected PDFs unlock directly in the reader; proprietary DRM stays locked.
- **Spreadsheet Cell Editor:** Saving cell edits writes plain unstyled XLSX cell values/formulas (colors, borders, merges, hyperlinks, and freeze panes are not preserved on save; an inline warning banner is displayed above the formula bar). Sheets exceeding `25,000` dense cells stay read-only in sparse mode.
- `MANAGE_EXTERNAL_STORAGE` requires Google Play policy declaration approval for Play Store distribution (standard for direct APK sideloading).
- Legacy binary Office formats (`.doc`, `.xls`, `.ppt` 97–2003) extract structured text, tables, and slides with binary-inspector fallback.
- On-device OCR (`play-services-mlkit-text-recognition:19.0.1`) and QR scanning (`play-services-code-scanner:16.1.0`) rely on Google Play Services on first use.
