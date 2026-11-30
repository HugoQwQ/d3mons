plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-backend-skiko") }

val skikoVersion = libs.versions.skiko.get()
val hostOs = System.getProperty("os.name").lowercase()
val hostArch = System.getProperty("os.arch").lowercase()
val skikoRuntime =
    when {
        hostOs.contains("win") && hostArch.contains("aarch64") -> "skiko-awt-runtime-windows-arm64"
        hostOs.contains("win") -> "skiko-awt-runtime-windows-x64"
        hostOs.contains("mac") && hostArch.contains("aarch64") -> "skiko-awt-runtime-macos-arm64"
        hostOs.contains("mac") -> "skiko-awt-runtime-macos-x64"
        hostArch.contains("aarch64") -> "skiko-awt-runtime-linux-arm64"
        else -> "skiko-awt-runtime-linux-x64"
    }

kotlin {
    explicitApi()
    jvmToolchain(21)
    jvm()

    sourceSets {
        jvmMain.dependencies {
            api(project(":render"))
            api(libs.skiko.awt)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(project(":shape"))
            implementation(project(":axis"))
            implementation(project(":interpolate"))
            runtimeOnly("org.jetbrains.skiko:$skikoRuntime:$skikoVersion")
        }
    }
}

ktfmt { kotlinLangStyle() }
