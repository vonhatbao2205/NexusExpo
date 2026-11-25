# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class com.nexus.expo.**$$serializer { *; }
-keepclassmembers class com.nexus.expo.** { *** Companion; }
# JNA + UniFFI generated bindings (Rust routing core)
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class uniffi.** { *; }
-dontwarn java.awt.**
# Ktor / Supabase
-dontwarn org.slf4j.**
-keep class io.github.jan.supabase.** { *; }
