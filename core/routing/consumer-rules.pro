# JNA resolves native methods, structure fields and annotated field names by reflection.
-keep class com.sun.jna.** { *; }
-keep class uniffi.nexus_core.** { *; }
-keepattributes *Annotation*,InnerClasses,EnclosingMethod
