plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}
kotlin {
    androidNativeArm64 {
        binaries.staticLib { baseName = "CmpAndroid" }
    }
    linuxX64 { binaries.executable { baseName = "CanvasSmoke" } }
    sourceSets.linuxX64Main {
        kotlin.srcDir("src/androidNativeArm64Main/kotlin")
        dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:${libs.versions.composeMultiplatform.get()}")
            implementation(libs.coroutines.core)
        }
    }
    sourceSets.androidNativeArm64Main.dependencies {
        implementation(project(":androidRuntime"))
        implementation(libs.coroutines.core)
    }
}
