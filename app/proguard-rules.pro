# Add project specific ProGuard rules here.
# See https://developer.android.com/studio/build/shrink-code for details.

# Release builds: strip verbose/debug/info/warning logging. These calls log
# paired PC names, Bluetooth addresses and a line per mouse-move report -
# useful in debug, a privacy leak and per-event overhead in release.
# Log.e is kept so genuine failures remain diagnosable from a bug report.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
