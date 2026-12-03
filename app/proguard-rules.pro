# Hallow Calculator for Android: no reflection-based serialisation, so the defaults are enough.
# Release builds drop debug/verbose/info log calls; the app never logs what you type.
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
