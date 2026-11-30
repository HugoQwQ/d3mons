plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-time") }

kotlin {
    explicitApi()
    jvmToolchain(21)
    jvm()

    sourceSets {
        commonMain.dependencies { implementation(libs.kotlinx.datetime) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

ktfmt { kotlinLangStyle() }
