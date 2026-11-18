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
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# --- Gson ---
# Card and Contact are saved to cards.json and read back by reflection, so their
# field names must survive R8 or saved cards stop loading.
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-keep class io.github.brigham4210.hobbycards.Card { <fields>; <init>(...); }
-keep class io.github.brigham4210.hobbycards.Contact { <fields>; <init>(...); }
# Keep generic type info for `object : TypeToken<...>() {}`.
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken
