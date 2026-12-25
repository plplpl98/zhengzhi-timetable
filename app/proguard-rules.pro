# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers class okhttp3.internal.** { *; }

# 支付宝 SDK：收银台通过反射回调 Activity 与 PayResult
-keep class com.alipay.** { *; }
-dontwarn com.alipay.**

# ZXing / journeyapps：扫码页由库反射创建，解码器按类名注册
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.journeyapps.**

# 本工程 data 包全部静态引用（Room 生成的实现类自带 keep），因此不再整包保留，
# 让 R8 裁掉未被使用的模型与解析器；仅保留 Room 实体的无参可见性以防未来序列化。
-keepclassmembers class cn.edu.zzy.timetable.data.TimetableDatabase { *; }