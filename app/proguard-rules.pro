# ProGuard rules for VSE Files
-keep class com.vse.files.ui.strings.** { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(...);
}

# Preserve PDFBox resources, CMaps, glyph lists, and font decoders
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-dontwarn com.tom_roush.**
-dontwarn org.bouncycastle.**
-dontwarn javax.imageio.**

# Preserve Google ML Kit Text Recognition & Code Scanner entry points
-keep class com.google.mlkit.vision.text.** { *; }
-keep class com.google.mlkit.vision.codescanner.** { *; }
-keep class com.google.mlkit.vision.barcode.** { *; }
-dontwarn com.google.mlkit.**
