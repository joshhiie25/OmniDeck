# JNI exports are resolved by org.omnideck.app.Core's binary name.
-keep class org.omnideck.app.Core { *; }

# Modo avanzado: cliente ADB (libadb-android) con Conscrypt y SPAKE2 por reflexi??n/JNI.
-keep class io.github.muntashirakon.adb.** { *; }
-keep class org.conscrypt.** { *; }
-keep class sun.security.** { *; }
-keep class android.sun.** { *; }
-keep class com.github.muntashirakon.** { *; }
-dontwarn org.conscrypt.**
-dontwarn sun.security.**
-dontwarn android.sun.**
-dontwarn io.github.muntashirakon.**
