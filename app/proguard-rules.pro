# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class dev.elogisss.majoscrobbler.**$$serializer { *; }
-keepclassmembers class dev.elogisss.majoscrobbler.** {
    *** Companion;
}
-keepclasseswithmembers class dev.elogisss.majoscrobbler.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class dev.elogisss.majoscrobbler.data.** { *; }

# SnakeYAML: clases de entrada y clases cuyo <clinit> usa Class.getPackage().getName().
# R8 las movió al paquete raíz y en Android getPackage() devuelve null para clases sin
# paquete -> ExceptionInInitializerError al crear SafeConstructor/Yaml al guardar reglas.
-keep class org.yaml.snakeyaml.Yaml { public *; }
-keep class org.yaml.snakeyaml.LoaderOptions { *; }
-keep class org.yaml.snakeyaml.DumperOptions { *; }
-keep class org.yaml.snakeyaml.constructor.SafeConstructor { *; }
-keep class org.yaml.snakeyaml.TypeDescription { *; }
-keep class org.yaml.snakeyaml.introspector.PropertySubstitute { *; }
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.FeatureDescriptor
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor

# WorkManager: constructores que instancia por reflexión
-keep class dev.elogisss.majoscrobbler.sync.ScrobbleSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
