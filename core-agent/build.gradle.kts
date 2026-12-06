plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core-model"))
    api(project(":provider-api"))
    api(project(":safety"))
    api(project(":tools"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.koin.core)

    testImplementation(kotlin("test-junit"))
    testImplementation(libs.kotlinx.coroutines.test)
}
