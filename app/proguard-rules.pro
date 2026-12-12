# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers class okhttp3.internal.** { *; }

# Keep app models if they are reflectively parsed in the future.
-keep class cn.edu.zzy.timetable.data.** { *; }