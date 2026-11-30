pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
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
    ":hierarchy",
    ":dsv",
    ":format",
    ":backend-svg",
    ":compose",
    ":backend-skiko",
    ":samples",
    ":examples",
    ":examples-compose",
)
