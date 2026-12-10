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
        google()
        mavenCentral()
        // Microsoft's feed, needed only for MSAL's "display-mask" dependency, which is not on Maven Central.
        // Limited to that one group so nothing else can be downloaded from it.
        exclusiveContent {
            forRepository {
                maven("https://pkgs.dev.azure.com/MicrosoftDeviceSDK/DuoSDK-Public/_packaging/Duo-SDK-Feed/maven/v1")
            }
            filter { includeGroup("com.microsoft.device.display") }
        }
    }
}

rootProject.name = "ExpenseTracker"
include(":app")
