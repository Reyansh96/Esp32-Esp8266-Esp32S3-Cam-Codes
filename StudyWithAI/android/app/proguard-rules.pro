# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.studywithai.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.studywithai.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# PDFBox-Android relies on a few desktop-only classes that are never reached.
-dontwarn org.apache.pdfbox.**
-dontwarn com.tom_roush.pdfbox.**
-dontwarn javax.**
-dontwarn java.awt.**
-keep class com.tom_roush.pdfbox.** { *; }
