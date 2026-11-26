# Keep kotlinx.serialization metadata for @Serializable route and pack classes.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** { *** Companion; *; }
