plugins {
    id("org.jetbrains.kotlin.jvm")
    alias(libs.plugins.ktfmt)
}

base { archivesName.set("d3mons-samples") }

kotlin { jvmToolchain(21) }

dependencies {
    api(project(":render"))
    api(project(":hierarchy"))
    api(project(":dsv"))
    implementation(project(":shape"))
    implementation(project(":axis"))
    implementation(project(":format"))
    implementation(project(":interpolate"))
    implementation(project(":color"))
}

ktfmt { kotlinLangStyle() }
