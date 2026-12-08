# Keep Telecom components and notification action receiver
-keep class com.metrodialer.app.telecom.MetroInCallService { *; }
-keep class com.metrodialer.app.telecom.CallActionReceiver { *; }
-keep class com.metrodialer.app.telecom.InCallActivity { *; }
-keep class com.metrodialer.app.MainActivity { *; }
-keep class com.metrodialer.app.widget.** { *; }

# MetroCore Turbo v2: Aggressive R8 devirtualization & hot-path inlining
-optimizationpasses 5
-allowaccessmodification
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
