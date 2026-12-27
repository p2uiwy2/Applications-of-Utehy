# Keep line numbers for crash debugging
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# AndroidX & Material
-dontwarn androidx.**
-dontwarn com.google.android.material.**

# WebView JS callbacks
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# org.json
-keep class org.json.** { *; }

# Keep Activities referenced in AndroidManifest.xml
-keep public class * extends android.app.Activity
-keep public class * extends androidx.appcompat.app.AppCompatActivity
