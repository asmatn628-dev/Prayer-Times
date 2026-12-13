# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep AndroidManifest receivers & widget providers
-keep public class com.example.service.PrayerAlarmReceiver { *; }
-keep public class com.example.widget.PrayerWidgetProvider { *; }
-keep public class com.example.widget.PrayerCompactWidgetProvider { *; }
-keep public class com.example.PrayerTimesApp { *; }
-keep public class com.example.MainActivity { *; }

