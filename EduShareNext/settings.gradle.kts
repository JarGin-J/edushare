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
        maven { url = uri("https://jitpack.io") } // compose-markdown 笔记编辑器
    }
}

rootProject.name = "EduShareNext"
include(":app")
include(":core:common")
include(":core:network")
include(":core:database")
include(":core:datastore")
include(":core:ui")
include(":core:navigation")
include(":feature:auth")
include(":feature:home")
include(":feature:course")
include(":feature:learningpass")
include(":feature:note")
include(":feature:discover")
include(":feature:analysis")
include(":feature:knowledge")
include(":feature:profile")
include(":domain:model")
include(":domain:repository")
include(":domain:usecase")
include(":data:repository")
include(":data:remote")
include(":data:local")
include(":data:mapper")
