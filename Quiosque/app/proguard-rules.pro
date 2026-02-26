# Keep BroadcastReceiver and DeviceAdminReceiver classes from being stripped by R8
-keep class com.kiosk.launcher.BootReceiver { *; }
-keep class com.kiosk.launcher.KioskDeviceAdminReceiver { *; }
-keep class com.kiosk.launcher.BuildConfig { *; }

# Keep all Activity, BroadcastReceiver, and DeviceAdminReceiver subclasses
-keep public class * extends android.app.Activity
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.app.admin.DeviceAdminReceiver

-dontwarn android.app.admin.**
