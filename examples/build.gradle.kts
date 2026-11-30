plugins {
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.ktfmt)
    application
}

base { archivesName.set("d3mons-examples") }

kotlin { jvmToolchain(21) }

application {
    mainClass.set("io.hugouwu.d3mons.examples.ExamplesKt")
    applicationDefaultJvmArgs = listOf("-Dfile.encoding=UTF-8")
}

tasks.named<JavaExec>("run") { workingDir = projectDir }

dependencies {
    implementation(project(":shape"))
    implementation(project(":axis"))
    implementation(project(":backend-svg"))
    implementation(project(":interpolate"))
    implementation(project(":format"))
}

ktfmt { kotlinLangStyle() }
