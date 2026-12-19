plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val vendor = rootProject.file("vendor")
val runtime = vendor.resolve("compose-multiplatform-core/compose/runtime")
kotlin {
    androidNativeArm64()
    sourceSets {
        commonMain {
            kotlin.srcDirs(runtime.resolve("runtime/src/commonMain/kotlin"), runtime.resolve("runtime-annotation/src/commonMain/kotlin"),
                vendor.resolve("android-collection/commonMain"), vendor.resolve("android-annotation/commonMain"))
            dependencies {
                implementation(libs.coroutines.core)
                implementation("org.jetbrains.kotlinx:atomicfu:0.28.0")
            }
        }
        val sharedNative by creating {
            dependsOn(commonMain.get())
            listOf("nonAndroidMain", "nonJvmMain", "nativeMain").forEach { kotlin.srcDir(runtime.resolve("runtime/src/$it/kotlin")) }
            listOf("nonJvmMain", "nativeMain").forEach { kotlin.srcDir(vendor.resolve("android-collection/$it")) }
            kotlin.srcDir(vendor.resolve("android-annotation/nonJvmMain"))
        }
        androidNativeArm64Main {
            dependsOn(sharedNative)
            kotlin.srcDirs(vendor.resolve("android-collection/unixMain"), vendor.resolve("android-collection/linuxMain"))
        }
    }
    sourceSets.all {
        languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        languageSettings.optIn("kotlin.contracts.ExperimentalContracts")
        languageSettings.optIn("androidx.compose.runtime.InternalComposeApi")
        languageSettings.optIn("androidx.compose.runtime.ExperimentalComposeApi")
    }
}
