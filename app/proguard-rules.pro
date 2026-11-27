# Keep kotlinx.serialization metadata for @Serializable route and pack classes.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** { *** Companion; *; }

# pdfbox-android (Remote Work manuals): optional JPEG2000 decoder is not bundled.
-dontwarn com.gemalto.jp2.**
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn org.bouncycastle.**
