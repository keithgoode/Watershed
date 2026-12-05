# Watershed release R8/ProGuard rules

# Preserve kotlinx.serialization metadata, generated serializers, and @Serializable models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.watershed.hydration.**$$serializer { *; }
-keepclassmembers class com.watershed.hydration.** {
    *** Companion;
}
-keepclasseswithmembers class com.watershed.hydration.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve domain models & enums used for persistence/serialization
-keep class com.watershed.hydration.domain.** { *; }

# Preserve Android components declared in AndroidManifest.xml
-keep public class * extends android.content.BroadcastReceiver {
    public <init>();
}
