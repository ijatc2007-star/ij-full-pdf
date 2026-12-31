# IJ FULL PDF — 100% Free & Offline Android PDF Suite (107 Tools)

**برمجة:** إبراهيم محمد جابر  
**موبايل:** `779794004`

A comprehensive, 100% free, 100% offline Android application implementing all **107 PDF, OCR, Image, Conversion, Editing, and On-Device AI tools** with zero subscriptions, zero ads, and zero cloud uploads.

## Download APK (Direct Link — v1.3.0)
- **Direct APK Download:** [IJ_FULL_PDF.apk](https://github.com/ijatc2007-star/ij-full-pdf/raw/main/releases/IJ_FULL_PDF.apk) (`42 MB`, Signed APK v2, ARM64 + ARMv7, Android 8.0+)
- **Latest Release:** [v1.3.0 — Live Camera Lens Offline Translator (AR Overlay)](https://github.com/ijatc2007-star/ij-full-pdf/releases/tag/v1.3.0)

## What's New in v1.3.0
- **Live Camera Lens Offline Translator (`الترجمة عبر توجيه عدسة الكاميرا`):**
  - Powered by **AndroidX CameraX 1.4** + **Tesseract 5 Line-Level OCR (`LiveOcrSession`)** + **ML Kit Offline Translation**.
  - Point your camera at any English or Arabic printed text to see **live AR translated overlay boxes** floating directly over the real-world text 100% offline!
  - Includes **Flashlight/Torch toggle**, **Freeze & Read mode**, **Source/Target language chips** (`EN`, `عربي`, `عربي+EN` → `العربية`, `English`, `FR`, `ES`, `DE`, `TR`), one-tap **Copy**, and **Save as Translated PDF**.
  - Accessible directly from the **Home Screen hero banner**, **Offline Dictionary tab**, and **Image Translation tool**.

## What's New in v1.2.0
- **Downloadable Offline Arabic Dictionary & Neural Translator (`القاموس أوفلاين`):**
  - Dedicated **Dictionary (`القاموس`)** tab in the bottom bar + inline download inside all translation tools.
  - One-tap download of the ~30 MB **Offline Arabic ↔ English Neural Model** (`ML Kit On-Device Translation`), plus optional French/Spanish/German/Turkish packs — once downloaded, translates entire PDFs, scanned PDFs, images, and sentences **100% offline**.
  - Built-in instant **Arabic ↔ English Dictionary** (150+ terms + save your own custom offline words).
- **Major Reliability Fixes Across All 107 Tools:**
  - **Magic-Byte File Detection:** Never fails on WhatsApp/Telegram/Downloads files with missing extensions or OEM MIME quirks.
  - **Memory-Safe Streaming Engine:** Processes PDF pages 1-by-1 and reuses a single Tesseract 5 OCR session (5× faster, zero OutOfMemory crashes on large PDFs).
  - **Automatic Arabic+English OCR Fallback:** `PDF to Word`, `PDF to Excel`, `PDF to TXT/RTF/MD`, `PDF Comparison`, `Replace PDF Text`, `ChatPDF`, and `AI Summarizer` automatically run offline Arabic+English OCR on scanned PDFs.
  - **Native Arabic Watermarks, Multi-Page Live Canvas Preview, Visual Word Redaction, `ImageDecoder` HEIC/EXIF Support, & AcroForm Auto-Detection.**

## Features (All 107 Tools Offline)
- **AI Tools (13):** IJ FULL PDF AI Agent, AI PDF Generator, AI Presentation Maker (PPTX + PDF), AI Invoice Generator, ChatPDF (local BM25 Q&A with page citations), AI Create Mindmaps, AI Summarizer, AI Analysis, ChatYouTube (offline transcript/SRT/VTT Q&A), PDF Form Filler, and Offline Dictionary/Glossary Translation (PDF, Image, Scanned PDF).
- **Image Tools (6):** AI Image Watermark/Logo/Sticker/Text Remover (local diffusion inpainting), Image Text Editor, Image Handwriting Remover.
- **AI File Processing (18):** Bundled Offline ML Kit OCR (OCR, Image/Screenshot/Handwriting/Cursive to Text, JPG to Word, Image to Excel, Math to LaTeX), Financial & Document Data Extraction (Bank Statement, Invoice, Receipt, Purchase Order to Excel), and Scan Enhancement (Enhance, Clean Up, Shadow Remover, Auto-Crop, Handwritten Notes Enhancer).
- **Convert (35):** PDF ↔ Word (`.docx`), Excel (`.xlsx`), PowerPoint (`.pptx`), TXT, RTF, Markdown, PNG, JPG, Long Image, PDF/A, Scanned PDF; plus ODT/ODS/ODP, HTML, EPUB, OFD, CAJ, SVG, CAD (DXF), HEIC, WebP, TIFF conversions.
- **Edit Files (16):** Interactive Touch Canvas Editor (Edit, Annotate, Eraser, Sign, Scanned PDF Editor), Word & Markdown Editors, Replace PDF Text, Edit Scanned PDF Text, Handwriting & Annotation Removers, Make PDF Fillable, Offline W-9 & W-4 Forms, Watermark Add/Remove, Metadata Editor.
- **PDF Tools (19):** Split, Merge, Crop, Cut, Rotate, Remove Pages, Deskew, Compress, Resize, Camera PDF Scanner, Repair, Flatten, Make PDF Searchable (invisible OCR text layer), Text to Outlines, AES Protect/Unlock, Sign PDF, PDF Comparison, and Permanent PDF Redaction.
- **Built-in Extras:** Offline PDF Reader with zoom & search + Saved Outputs Manager (`Downloads/IJ_FULL_PDF`).

## Build from Source
```bash
gradle testDebugUnitTest assembleRelease
```
