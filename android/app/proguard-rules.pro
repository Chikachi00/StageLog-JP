# StageLog JP ProGuard / R8 rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations

# Keep app models, DTOs, and Room entities
-keep class com.chikachi.stagelog.core.model.** { *; }
-keep class com.chikachi.stagelog.core.local.** { *; }
-keep class com.chikachi.stagelog.core.network.** { *; }

# kotlinx.serialization
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-dontwarn kotlinx.serialization.**
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep,includedescriptorclasses class com.chikachi.stagelog.**$$serializer { *; }
-keepclassmembers class com.chikachi.stagelog.** {
    *** Companion;
}
-keepclasseswithmembers class com.chikachi.stagelog.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor / OkHttp / Supabase
-dontwarn io.ktor.**
-dontwarn io.github.jan.supabase.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn java.lang.instrument.**
-dontwarn sun.misc.Unsafe

# Room & Glance
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(...);
}

# osmdroid native map
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }
