-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn java.lang.management.**
-dontwarn javax.naming.**
-dontwarn org.ietf.jgss.**
-dontwarn org.objectweb.asm.**

-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Имена зашиты в нативном коде
-keep class org.lwjgl.** { *; }
-keep class com.oracle.dalvik.** { *; }
-keep class com.movtery.zalithlauncher.** { *; }

# Весь код лаунчера: Gson читает поля через рефлексию, JNI и манифест ищут классы по имени
-keep class dev.voxelith.launcher.** { *; }

-keep class top.fifthlight.touchcontroller.** { *; }

# Gson
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.google.gson.stream.** { *; }
-keep class net.burningtnt.terracotta.** { *; }
