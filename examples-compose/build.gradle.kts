plugins {
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-examples-compose") }

kotlin { jvmToolchain(21) }

tasks.register<JavaExec>("renderPreview") {
    group = "verification"
    description = "Renders the Compose demo headlessly to a PNG."
    mainClass.set("io.hugouwu.d3mons.examples.compose.RenderPreviewKt")
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = projectDir
}

compose.desktop { application { mainClass = "io.hugouwu.d3mons.examples.compose.DemoKt" } }

dependencies {
    implementation(project(":compose"))
    implementation(project(":samples"))
    implementation(project(":shape"))
    implementation(project(":axis"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
}

ktfmt { kotlinLangStyle() }
