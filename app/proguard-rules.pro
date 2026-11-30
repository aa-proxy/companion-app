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

-keep class com.github.deadknight.aaproxycompanion.service.apis.models.** { *; }
-keep interface com.github.deadknight.aaproxycompanion.service.apis.models.** { *; }
-keep enum com.github.deadknight.aaproxycompanion.service.apis.models.** { *; }

-keepnames class com.github.deadknight.aaproxycompanion.car.AAProxyRSCarAppService { *; }
-keepnames class com.github.deadknight.aaproxycompanion.car.NavigationCarAppService { *; }
-keepnames class com.github.deadknight.aaproxycompanion.car.PluginCarAppService { *; }
-keep class com.github.deadknight.aaproxycompanion.car.model.* { *; }

-keepnames class com.github.deadknight.aaproxycompanion.car.vec.HUConnectionReceiver
-keepnames class com.github.deadknight.aaproxycompanion.car.vec.VecService

-keep class com.github.deadknight.aaproxycompanion.plugin.model.* { *; }
-keep class com.github.deadknight.aaproxycompanion.plugin.PluginContract { *; }
-keep class com.github.deadknight.aaproxycompanion.plugin.PluginJson { *; }

# AIDL interfaces / generated Stub / Proxy classes
-keep class com.github.deadknight.aaproxycompanion.plugin.aidl.** { *; }
-keep interface com.github.deadknight.aaproxycompanion.plugin.aidl.** { *; }
-keep class com.github.deadknight.aaproxycompanion.plugin.IAAProxyPlugin* { *; }
-keep interface com.github.deadknight.aaproxycompanion.plugin.IAAProxyPlugin* { *; }

# Moshi generated adapters
-keep class **JsonAdapter { *; }
-keep class **JsonAdapter_* { *; }
-keep class **_JsonAdapter { *; }

# Remote Compose, because alpha/internal APIs + reflection-ish/generated document usage
-keep class androidx.compose.remote.** { *; }
-keep interface androidx.compose.remote.** { *; }

-dontwarn com.facebook.proguard.annotations.DoNotStrip
-dontwarn javax.lang.model.element.Modifier

-keep class com.facebook.** { *; }
-keep interface com.facebook.** { *; }
-keep enum com.facebook.** { *; }

-keep interface com.github.deadknight.aaproxycompanion.ui.shared.DoNotStrip

-keep class android.support.car.** { *; }
-keep class com.google.android.gms.car.** { *; }
-keep class com.google.android.apps.auto.sdk.service.** { *; }
-keep class b.b.b.a.a.a.h.** { *; }

-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}

# Do not strip any method/class that is annotated with @DoNotStrip
-keep @com.github.deadknight.aaproxycompanion.ui.shared.DoNotStrip class * { *; }
-keep @com.github.deadknight.aaproxycompanion.ui.shared.DoNotStrip enum * { *; }
-keep @com.github.deadknight.aaproxycompanion.ui.shared.DoNotStrip interface * { *; }
-keepclassmembers class ** {
  @com.github.deadknight.aaproxycompanion.ui.shared.DoNotStrip public *;
}

#
#-dontshrink
#-dontoptimize
#
#r8 full start
-dontnote org.xmlpull.v1.**
-keep class org.xmlpull.** { *; }
-keepclassmembers class org.xmlpull.** { *; }

-keep class android.content.res.XmlResourceParser
-keep class org.xmlpull.v1.XmlPullParser
-dontwarn android.content.res.**

# Keep generic signature of Call, Response (R8 full mode strips signatures from non-kept items).
 -keep,allowobfuscation,allowshrinking interface retrofit2.Call
 -keep,allowobfuscation,allowshrinking class retrofit2.Response

 # With R8 full mode generic signatures are stripped for classes that are not
 # kept. Suspend functions are wrapped in continuations where the type argument
 # is used.
 -keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
 #r8 full end