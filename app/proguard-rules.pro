# GastosPH release R8 / ProGuard rules (Phase 11 QA & Release).

# Preserve enum constant names persisted by Room TypeConverters, RecurrenceRule,
# and encrypted backup JSON serialization (valueOf / .name).
-keepclassmembers enum com.gastosph.app.data.local.entity.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers enum com.gastosph.app.domain.model.RecurrenceFrequency {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve kotlinx.serialization DTOs and Navigation Compose type-safe routes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.gastosph.app.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.gastosph.app.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.gastosph.app.presentation.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.gastosph.app.presentation.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.gastosph.app.core.update.** {
    *** Companion;
}
-keepclasseswithmembers class com.gastosph.app.core.update.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# SQLCipher native bridge safeguards.
-keep class net.zetetic.** { *; }
-keep class net.sqlcipher.** { *; }

# Defense-in-depth: strip any transitive debug/verbose logging in release (NFR-SEC-005).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
