pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()
        google()
        mavenCentral()
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.d4rken-org.porter-api")
            }
        }
    }
}

rootProject.name = "EnforceDoze"
include(":app")
