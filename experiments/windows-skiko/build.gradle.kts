plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val importLibrary = providers.gradleProperty("windowsSkikoImportLibrary")
val upstream = rootProject.layout.projectDirectory.dir("vendor/skiko/skiko/src")

kotlin {
    linuxX64()
    mingwX64 {
        if (importLibrary.isPresent) {
            binaries.executable {
                baseName = "CmpWinSkikoSmoke"
                entryPoint = "org.jetbrains.skiko.mingwSmokeMain"
                linkerOpts(importLibrary.get())
            }
        }
    }

    sourceSets.all {
        languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
        languageSettings.optIn("org.jetbrains.skiko.InternalSkikoApi")
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(upstream.dir("commonMain/kotlin"))
            dependencies {
                implementation(libs.coroutines.core)
            }
        }
        listOf(mingwX64Main, linuxX64Main).forEach { target ->
            target.configure {
                kotlin.srcDirs(upstream.dir("nativeMain/kotlin"), upstream.dir("nativeJsMain/kotlin"))
                if (name == "mingwX64Main") kotlin.exclude("**/Library.native.kt")
                languageSettings.optIn("kotlin.native.SymbolNameIsInternal")
                if (name == "mingwX64Main" && importLibrary.isPresent) kotlin.srcDir("src/linkSmoke/kotlin")
            }
        }
    }
}
