# Standard Android rules
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod

# Firebase & Google Play Services
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# AdMob - Core
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.** { *; }
-dontwarn com.google.android.gms.ads.**

# AdMob - Native Ads (Critical for release builds)
-keep class com.google.android.gms.ads.nativead.** { *; }
-keep class com.google.android.gms.ads.formats.** { *; }
-keepclassmembers class com.google.android.gms.ads.nativead.NativeAdView { *; }

# AdMob Mediation
-keep class com.google.android.gms.ads.mediation.** { *; }
-keep class com.google.android.gms.ads.initialization.** { *; }
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }

# Facebook Audience Network (used in cc_ads)
-keep class com.facebook.ads.** { *; }
-dontwarn com.facebook.ads.**

# WebView for ads JS bridge
-keepclassmembers class * extends android.webkit.WebViewClient {
    public void *(android.webkit.WebView, java.lang.String, android.graphics.Bitmap);
    public boolean *(android.webkit.WebView, java.lang.String);
}

# RecyclerView (needed for native ad in list)
-keep class androidx.recyclerview.widget.** { *; }

# Project specific
-keep class com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.** { *; }
-keep class vocsy.ads.** { *; }

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepnames class kotlinx.coroutines.android.AndroidExceptionPreHandler {}
-keepnames class kotlinx.coroutines.android.AndroidDispatcherFactory {}
-dontwarn kotlinx.coroutines.**

# Glide
-keep public class * extends com.bumptech.glide.module.AppGlideModule
-keep public class * extends com.bumptech.glide.module.LibraryGlideModule
-keep class com.bumptech.glide.** { *; }
-dontwarn com.bumptech.glide.**

# Support/AndroidX libraries
-dontwarn androidx.**
-dontwarn android.support.**

# SLF4J (Added to fix R8 failure)
-dontwarn org.slf4j.**

# General rule for missing library classes if they don't affect runtime
-ignorewarnings
