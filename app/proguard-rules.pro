# Keep kotlinx.serialization models & generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class de.fisch981.dockernet.data.**$$serializer { *; }
-keepclassmembers class de.fisch981.dockernet.data.** {
    *** Companion;
}
-keepclasseswithmembers class de.fisch981.dockernet.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Okio warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
