# Keep readable stack traces in release builds.
-keepattributes SourceFile,LineNumberTable

# Keep enum metadata for persisted enum serialization (valueOf / values).
-keepclassmembers enum com.motoveyn.app.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep AndroidViewModel constructors used via reflection by ViewModelProvider.
-keepclassmembers class com.motoveyn.app.viewmodel.MotoveynViewModel {
    public <init>(android.app.Application);
}

# Keep explicitly annotated entry points.
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
    @androidx.annotation.Keep <fields>;
}
