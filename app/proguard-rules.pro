# R8/ProGuard rules for PocketForge.
# Keep rules are added alongside the features that need them (serialization,
# Room, Koin). Never add rules that weaken secret redaction or logging hygiene.

# kotlinx.serialization (used by provider adapters)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
