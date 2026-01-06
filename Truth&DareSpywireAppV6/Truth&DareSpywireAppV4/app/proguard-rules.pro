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

-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# --- Keep data models used by Gson ---
# Keep class and all its members (fields & methods)
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Keep all classes that extend/implement data model entities
-keep class com.truthdare.spinthebottle.data.model.** { *; }

# Keep the DatabaseSeeder and its nested data class
-keep class com.truthdare.spinthebottle.ui.helper.DatabaseSeeder$JsonQuestion { *; }

# Gson uses reflection, so prevent it from stripping or renaming fields
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations

# Optional: keep all your helper classes (they may also use reflection)
-keep class com.truthdare.spinthebottle.ui.helper.** { *; }

# If you use Room:
-keep class androidx.room.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep interface * extends androidx.room.RoomDatabase
