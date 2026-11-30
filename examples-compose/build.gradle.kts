plugins {
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-examples-compose") }

kotlin { jvmToolchain(21) }

compose.desktop { application { mainClass = "io.hugouwu.d3mons.examples.compose.DemoKt" } }

dependencies {
    implementation(project(":compose"))
    implementation(project(":shape"))
    implementation(project(":axis"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
}

ktfmt { kotlinLangStyle() }
