-keepattributes Signature
-keepattributes *Annotation*

-keep class lt.kaunas.meteo.data.model.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
