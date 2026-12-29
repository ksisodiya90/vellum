# Narrowed -dontwarn rules for optional desktop/JNDI references in BouncyCastle & ML Kit (L6).
-dontwarn org.bouncycastle.jce.provider.**
-dontwarn org.bouncycastle.jcajce.provider.asymmetric.**
-dontwarn org.bouncycastle.crypto.params.**
-dontwarn org.bouncycastle.util.encoders.**
-dontwarn javax.naming.**
-dontwarn org.ietf.jgss.**
-dontwarn com.google.mlkit.vision.text.chinese.**
-dontwarn com.google.mlkit.vision.text.devanagari.**
-dontwarn com.google.mlkit.vision.text.japanese.**
-dontwarn com.google.mlkit.vision.text.korean.**
-dontwarn com.google.android.gms.**

# Strip all Android Log calls & stack traces in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
}
-assumenosideeffects class java.lang.Throwable {
    public void printStackTrace();
}
