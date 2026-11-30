plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.ktfmt) apply false
}

allprojects {
    group = "io.hugouwu.d3mons"
    version = "0.1.0-SNAPSHOT"
}
