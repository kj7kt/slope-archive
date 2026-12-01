# Slope Archive ProGuard / R8 Rules

# Keep Android entry points & BroadcastReceivers
-keep public class com.mediawave.viewer.MainActivity { *; }
-keep public class com.mediawave.viewer.playback.PlaybackAlarmReceiver { *; }

# Keep ViewModels
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}

# Suppress noisy warnings from optional Java/Android reflection
-dontwarn java.lang.invoke.**
