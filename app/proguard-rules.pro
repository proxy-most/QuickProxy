# Keep JNI bridge methods
-keep class com.quickproxy.app.vpn.Tun2ProxyBridge {
    *;
}

# Keep kotlinx.serialization model classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.quickproxy.app.model.**$$serializer { *; }
-keepclassmembers class com.quickproxy.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.quickproxy.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
