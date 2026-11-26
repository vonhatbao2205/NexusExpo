# libjnidispatch uses Java class, field and method names through JNI.
-keep class com.sun.jna.** { *; }

# JNA discovers implementations (including callbacks outside its own package) by reflection.
-keep class * implements com.sun.jna.** { *; }

# UniFFI's generated Library functions map by name to Rust exports. JNA also
# reflects on nested ByValue structures, named fields and callback signatures.
-keep class uniffi.** { *; }

# JNA reads @Structure.FieldOrder and inspects enclosing/nested structure types.
-keepattributes *Annotation*,InnerClasses,EnclosingMethod

# The shared JNA jar also has desktop window helpers. Android routing uses no AWT.
-dontwarn java.awt.**
