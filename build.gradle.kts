// Top-level build file for Daddy's Safety (Parent & Kids apps).
// AGP 9.0.1 includes built-in Kotlin support (2.2.10+ baseline).
// Do NOT apply org.jetbrains.kotlin.android on Android modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.google.services) apply false
}
