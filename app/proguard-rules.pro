# Keep PDFBox and Tesseract4Android JNI classes intact
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.googlecode.tesseract.** { *; }
-keep class com.googlecode.leptonica.** { *; }
-dontwarn org.bouncycastle.**
