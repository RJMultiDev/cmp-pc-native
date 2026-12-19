plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}

group = "rj.compose"
version = "0.1.5"

kotlin {
    mingwX64()
    linuxX64()
    macosArm64()
    sourceSets.commonMain.dependencies {
        api("org.jetbrains.compose.runtime:runtime:${libs.versions.composeMultiplatform.get()}")
    }
    sourceSets.macosArm64Main.dependencies {
        api("org.jetbrains.compose.material3:material3:1.13.0-rc01")
    }
    sourceSets.linuxX64Main { languageSettings.optIn("kotlin.native.SymbolNameIsInternal") }
    sourceSets.linuxX64Main.dependencies {
        api(project(":windowsComposeMaterial3"))
        implementation(libs.coroutines.core)
    }
    sourceSets.mingwX64Main.dependencies {
        api(project(":windowsComposeMaterial3"))
    }
}

// Keep the individual modules available to existing consumers.
subprojects {
    group = "rj.compose"
    version = "0.1.5"
}

if (providers.gradleProperty("desktopSmoke").isPresent) {
    kotlin {
        listOf(linuxX64(), macosArm64(), mingwX64()).forEach { target ->
            target.compilations.getByName("main").defaultSourceSet.apply {
                kotlin.srcDir("src/smoke/kotlin")
                dependencies { implementation(libs.coroutines.core) }
            }
            target.binaries.executable {
                baseName = "DesktopSmoke"
                entryPoint = "androidx.compose.ui.window.desktopSmoke"
                if (target.name == "mingwX64") {
                    providers.gradleProperty("windowsSkikoImportLibrary").orNull?.let { linkerOpts(it, "-limm32") }
                }
                if (target.name == "linuxX64") {
                    linkerOpts("-L${layout.buildDirectory.dir("linux").get().asFile}", "-lCmpLinux", "-L/usr/lib/x86_64-linux-gnu", "-L/usr/lib", "-lSDL2")
                }
            }
        }
    }
}
