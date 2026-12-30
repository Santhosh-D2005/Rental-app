# Preserve line numbers for Crashlytics / Play Console stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve generic signatures and annotations for Firestore, Coroutines, and Compose
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep Firestore reflection data models intact
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** { *; }

# Keep Firebase Auth & Firestore classes
-dontwarn com.google.firebase.**
-keepattributes Exceptions

# Google Mobile Ads (AdMob) SDK
-keep public class com.google.android.gms.ads.** {
    public *;
}
-keep public class com.google.ads.** {
    public *;
}
-dontwarn com.google.android.gms.ads.**

# Jetpack Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# OkHttp / Coil optional warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
