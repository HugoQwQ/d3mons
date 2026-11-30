pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "d3mons"

include(
    ":geometry",
    ":array",
    ":color",
    ":scale",
    ":interpolate",
    ":time",
    ":render",
    ":shape",
    ":axis",
    ":format",
    ":backend-svg",
    ":examples",
)
