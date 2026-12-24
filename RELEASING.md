# Releasing to Maven Central

Publishing uses the GradleUp Nmcp plugin and the Sonatype Central Portal Publisher API. The `io.github.gplaider` namespace is verified on Central Portal.

## Prerequisites

Set these Gradle properties in `~/.gradle/gradle.properties`, or expose them as environment variables with the names shown in parentheses:

- `mavenCentralUsername` (`MAVEN_CENTRAL_USERNAME`): Central Portal user token username.
- `mavenCentralPassword` (`MAVEN_CENTRAL_PASSWORD`): Central Portal user token password.
- `signingKeyBase64` (`SIGNING_KEY_BASE64`): base64-encoded ASCII-armored PGP secret key, or `signingKey` (`SIGNING_KEY`) for the raw ASCII-armored key.
- `signingPassword` (`SIGNING_PASSWORD`): PGP key passphrase.

Generate a Central Portal token from **View User Tokens** on <https://central.sonatype.com/>. Upload the matching public key to a keyserver such as `keys.openpgp.org` before publishing. Keep secret keys, tokens, and passphrases out of the repository.

The Android module needs `ANDROID_HOME` or `local.properties` with `sdk.dir`; pass `-Plibusboid.includeAndroid=true` when the SDK is provided through `ANDROID_HOME` if Android is otherwise skipped.

## Publish

Update `version` in `build.gradle.kts` and the release notes, commit and tag the release, then run:

```sh
./gradlew -Plibusboid.includeAndroid=true \
  :libusboid-core:test \
  :libusboid-android:testDebugUnitTest \
  :libusboid-android:assembleRelease

./gradlew -Plibusboid.includeAndroid=true publishAggregationToCentralPortal
```

Nmcp uploads the signed bundle for all published projects and waits for validation. By default the deployment is published automatically (`mavenCentralPublishingType=AUTOMATIC` or `MAVEN_CENTRAL_PUBLISHING_TYPE=AUTOMATIC`). Set it to `USER_MANAGED` to validate without releasing so the deployment can be approved from the Central Portal UI.

Published coordinates:

- `io.github.gplaider:libusboid-core:<version>` (JAR, sources, javadoc, Gradle metadata, POM)
- `io.github.gplaider:libusboid-android:<version>` (AAR, sources, javadoc, Gradle metadata, POM; depends on `libusboid-core`)
