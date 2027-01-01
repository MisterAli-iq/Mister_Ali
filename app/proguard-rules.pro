# Project-specific R8 / ProGuard optimization & keep rules

# Keep line numbers for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }

# Keep app data models, enums (used via valueOf), JSON/Firestore/Room/Add-on/Prayer DTOs
-keep class com.example.model.** { *; }
-keep class com.example.data.firebase.** { *; }
-keep class com.example.prayer.** { *; }
-keep class com.example.addons.** { *; }
-keep class com.example.montage.** { *; }
-keep class com.example.data.remote.AppUpdate* { *; }
-keep class com.example.ui.viewmodel.ScreenTab { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Room entities, DAOs, and generated database implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.** { *; }

# Keep WebView @JavascriptInterface callbacks
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Media3 / ExoPlayer / Transformer classes instantiated via reflection
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep Firebase / Firestore / Auth / App Check / Credentials / Google ID runtime reflection targets
-keepattributes Signature
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# OkHttp / Okio / Coil optional platform classes
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn coil.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn java.lang.invoke.**
-dontwarn sun.misc.Unsafe
