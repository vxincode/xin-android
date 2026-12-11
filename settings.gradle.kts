pluginManagement {
    repositories {
        // 国内网络访问 Google Maven 慢时，可以把 google() 换成：
        // maven("https://maven.aliyun.com/repository/google")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 同上，mavenCentral() 可以换成：
        // maven("https://maven.aliyun.com/repository/central")
        google()
        mavenCentral()
    }
}

rootProject.name = "BlogAdmin"
include(":app")
