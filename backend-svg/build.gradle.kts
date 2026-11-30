plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-backend-svg") }

kotlin {
    explicitApi()
    jvmToolchain(21)
    jvm()

    sourceSets {
        commonMain.dependencies { api(project(":render")) }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(project(":shape"))
            implementation(project(":axis"))
        }
    }
}

ktfmt { kotlinLangStyle() }
