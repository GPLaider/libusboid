import java.util.Base64
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.plugins.signing.SigningExtension

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.1.0" apply false
    id("org.jetbrains.kotlin.android") version "2.1.0" apply false
    id("com.android.library") version "8.9.1" apply false
}

allprojects {
    group = "io.github.gplaider"
    version = "1.0.0"
}

fun secret(envName: String, propertyName: String): String? =
    providers.environmentVariable(envName).orNull ?: providers.gradleProperty(propertyName).orNull

subprojects {
    plugins.withId("maven-publish") {
        apply(plugin = "signing")

        val publishing = extensions.getByType(PublishingExtension::class.java)
        val signing = extensions.getByType(SigningExtension::class.java)

        val signingKeyBase64 = secret("SIGNING_KEY_BASE64", "signingKeyBase64")
        val signingKey = secret("SIGNING_KEY", "signingKey") ?: signingKeyBase64?.let {
            String(Base64.getMimeDecoder().decode(it.trim()), Charsets.UTF_8)
        }
        val signingPassword = secret("SIGNING_PASSWORD", "signingPassword") ?: ""

        if (!signingKey.isNullOrBlank()) {
            signing.useInMemoryPgpKeys(signingKey, signingPassword)
            signing.isRequired = true
        } else {
            signing.isRequired = false
        }

        publishing.publications.withType(MavenPublication::class.java).configureEach {
            pom {
                name.set(project.name)
                description.set(
                    "libusboid: Kotlin USB Mass Storage (Bulk-Only Transport / SCSI) " +
                        "block device library for Android and the JVM.",
                )
                url.set("https://github.com/GPLaider/libusboid")
                licenses {
                    license {
                        name.set("GNU General Public License v3.0 or later")
                        url.set("https://www.gnu.org/licenses/gpl-3.0.html")
                        distribution.set("repo")
                    }
                }
                developers {
                    developer {
                        id.set("GPLaider")
                        name.set("GPLaider")
                        email.set("gplaider@tuta.io")
                        url.set("https://github.com/GPLaider")
                    }
                }
                scm {
                    connection.set("scm:git:https://github.com/GPLaider/libusboid.git")
                    developerConnection.set("scm:git:ssh://git@github.com/GPLaider/libusboid.git")
                    url.set("https://github.com/GPLaider/libusboid")
                }
            }
            signing.sign(this)
        }
    }
}
