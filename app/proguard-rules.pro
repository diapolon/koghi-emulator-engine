-keep public class it.koghisoft.engine.*Activity
# Chiamate dal codice nativo di SDL per nome.
-keep class org.libsdl.app.** { *; }
-dontwarn org.jetbrains.annotations.**
-keepclasseswithmembernames class it.koghisoft.engine.** { native <methods>; }
-keep class it.koghisoft.engine.RecentProvider { <init>(); }
