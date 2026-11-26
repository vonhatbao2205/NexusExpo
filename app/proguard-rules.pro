# Serialization and JNA inspect annotations and the enclosing types of companions and structures.
-keepattributes *Annotation*,InnerClasses,EnclosingMethod

# Asset, saved-state, and remote schemas can be reached through generated serializer lookup.
-keep,includedescriptorclasses class com.nexus.expo.**$$serializer { *; }
# Reflective serializer lookup starts with the Companion field on the declaring class.
-keepclassmembers class com.nexus.expo.** { *** Companion; }
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }

# Supabase installs auth, PostgREST and realtime plugins. Preserve the existing release
# boundary until a minified build can exercise sign-in, row decoding and subscriptions.
-keep class io.github.jan.supabase.** { *; }
# Ktor's optional JVM logging backend is absent on Android.
-dontwarn org.slf4j.**

# The routing AAR supplies all JNA/UniFFI rules. Room, Hilt and Filament ship
# consumer rules for generated implementations and JNI. ZXing is called directly.
