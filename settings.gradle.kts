import java.util.Properties

pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

plugins {
    id("com.gradleup.nmcp.settings") version "1.6.2"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

nmcpSettings {
    centralPortal {
        username.set(
            providers.gradleProperty("mavenCentralUsername").orNull
                ?: providers.environmentVariable("MAVEN_CENTRAL_USERNAME").orNull
                ?: "",
        )
        password.set(
            providers.gradleProperty("mavenCentralPassword").orNull
                ?: providers.environmentVariable("MAVEN_CENTRAL_PASSWORD").orNull
                ?: "",
        )
        publishingType.set(
            providers.gradleProperty("mavenCentralPublishingType").orNull
                ?: providers.environmentVariable("MAVEN_CENTRAL_PUBLISHING_TYPE").orNull
                ?: "AUTOMATIC",
        )
        validationTimeout.set(java.time.Duration.ofMinutes(30))
    }
}

rootProject.name = "libusboid"

include(":libusboid-core")

fun hasAndroidSdk(): Boolean {
    if (!System.getenv("ANDROID_HOME").isNullOrBlank()) return true
    if (!System.getenv("ANDROID_SDK_ROOT").isNullOrBlank()) return true
    val localProps = file("local.properties")
    if (localProps.isFile) {
        val props = Properties()
        localProps.inputStream().use { props.load(it) }
        if (!props.getProperty("sdk.dir").isNullOrBlank()) return true
    }
    return false
}

val includeAndroidOverride = providers.gradleProperty("libusboid.includeAndroid").orNull
val includeAndroid = when (includeAndroidOverride?.lowercase()) {
    "true" -> true
    "false" -> false
    else -> hasAndroidSdk()
}

if (includeAndroid) {
    include(":libusboid-android")
} else {
    logger.lifecycle(
        "libusboid: skipping :libusboid-android (no ANDROID_HOME/ANDROID_SDK_ROOT/local.properties). " +
            "Set ANDROID_HOME or pass -Plibusboid.includeAndroid=true to include it.",
    )
}
