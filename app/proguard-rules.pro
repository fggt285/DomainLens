# 首版 release 未开启混淆（isMinifyEnabled = false），保留规则供后续开启时使用。

# kotlinx.serialization：保留 @Serializable 类与生成的 serializer
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.domainlens.app.**$$serializer { *; }
-keepclassmembers class com.domainlens.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.domainlens.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# dnsjava 用到反射与 JNDI 相关类，开启混淆时需保留
-keep class org.xbill.DNS.** { *; }
-dontwarn org.xbill.DNS.**

# Retrofit / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepattributes Signature, Exceptions