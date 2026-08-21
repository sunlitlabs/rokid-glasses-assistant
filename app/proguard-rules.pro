# Add project specific ProGuard rules here.
# https://developer.android.com/studio/build/shrink-code

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sunlitlabs.rokidassistant.**$$serializer { *; }
-keepclassmembers class com.sunlitlabs.rokidassistant.** {
    *** Companion;
}
-keepclasseswithmembers class com.sunlitlabs.rokidassistant.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Rokid CXR-L SDK is a closed-source AAR; keep it intact rather than risk
# shrinking/obfuscating something it relies on via reflection.
-keep class com.rokid.cxr.** { *; }
-dontwarn com.rokid.cxr.**
