plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-axis") }

kotlin {
    explicitApi()
    jvmToolchain(21)
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(project(":render"))
            api(project(":scale"))
            api(project(":format"))
            api(project(":array"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(project(":backend-svg"))
        }
    }
}

ktfmt { kotlinLangStyle() }
