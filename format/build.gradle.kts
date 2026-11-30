plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-format") }

kotlin {
    explicitApi()
    jvmToolchain(21)
    jvm()

    sourceSets { commonTest.dependencies { implementation(kotlin("test")) } }
}

ktfmt { kotlinLangStyle() }
