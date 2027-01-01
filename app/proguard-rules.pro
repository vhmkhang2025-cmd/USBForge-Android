# Keep JNI bridge methods
-keep class com.usbforge.bootmaker.core.NativeBridge {
    native <methods>;
}

# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.usbforge.bootmaker.model.**$$serializer { *; }
-keepclassmembers class com.usbforge.bootmaker.model.** {
    *** Companion;
}
