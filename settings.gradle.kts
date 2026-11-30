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
    ":render",
    ":backend-svg",
)
