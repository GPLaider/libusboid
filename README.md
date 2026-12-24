# libusboid

libusboid is a Kotlin library for accessing USB Mass Storage devices from Android USB hosts over Bulk-Only Transport (BOT) and SCSI commands. It originated from [rufid](https://github.com/GPLaider/rufid). It reads and writes existing block data through explicit logical block addresses as defined by [BlockDevice](libusboid-core/src/main/kotlin/io/github/gplaider/libusboid/BlockDevice.kt). It is not a file system, does not support USB Attached SCSI (UAS), and does not format or partition media. See [docs/USB_BOT_COMPATIBILITY.md](docs/USB_BOT_COMPATIBILITY.md) for the transport and safety contract, and [CHANGELOG.md](CHANGELOG.md) for release history. Current release: 1.0.0.

## Installation

libusboid is published to Maven Central under `io.github.gplaider`. Make sure `mavenCentral()` is available to your project's dependency resolution, then add the dependency:

```kotlin
dependencies {
    // Android support; includes libusboid-core transitively.
    implementation("io.github.gplaider:libusboid-android:1.0.0")
}
```

For pure-JVM use without the Android module:

```kotlin
dependencies {
    implementation("io.github.gplaider:libusboid-core:1.0.0")
}
```

## Requirements and setup

Android support uses `minSdk 21` and `compileSdk 36`. Consume the Maven Central artifacts above, or include `:libusboid-core` and `:libusboid-android` as source modules in a compatible Gradle project.

Run the pure JVM tests with `./gradlew -Plibusboid.includeAndroid=false :libusboid-core:test`.

Run the Android unit tests and release build with `./gradlew :libusboid-android:testDebugUnitTest :libusboid-android:assembleRelease`. This requires JDK 21 and `ANDROID_HOME`.

## Opening a device

[UsbMassStorageDevice](libusboid-android/src/main/kotlin/io/github/gplaider/libusboid/android/UsbMassStorageDevice.kt) describes a discovered BOT interface with class `0x08`, subclass `0x06`, protocol `0x50`, and one bulk IN plus one bulk OUT endpoint. Discovery lists candidates but does not choose one. The application must let the user select the device and obtain Android USB permission before calling [UsbDeviceOpener](libusboid-android/src/main/kotlin/io/github/gplaider/libusboid/android/UsbDeviceOpener.kt). Opening without permission fails.

Keep all USB and SCSI calls off the main thread. A handle owns its USB connection, so only one caller may use a handle at a time.

## Read-only example

This example accepts a device the user has already selected and only reads block 0. It never chooses a device or writes data.

```kotlin
import io.github.gplaider.libusboid.android.UsbMassStorageDevice
import io.github.gplaider.libusboid.android.UsbDeviceOpener

fun readFirstBlock(selected: UsbMassStorageDevice): ByteArray {
    // Call from a worker thread after USB permission is granted.
    UsbDeviceOpener.open(selected).use { disk ->
        val block = ByteArray(disk.blockSize)
        check(disk.readBlocks(0, block) == disk.blockSize)
        return block
    }
}
```

## Writes and verification

Plain `writeBlocks` sends SCSI WRITE commands without a readback. Default transport settings in [UsbPipe](libusboid-core/src/main/kotlin/io/github/gplaider/libusboid/UsbPipe.kt) use at most 4 KiB per bulk OUT request, 16 KiB per bulk IN request, and at most eight blocks per write command.

A checked write, `writeVerifiedBatch` on [ScsiBlockDevice](libusboid-core/src/main/kotlin/io/github/gplaider/libusboid/ScsiBlockDevice.kt), synchronizes the device cache and reads the written data back immediately for comparison. If completion becomes ambiguous, the handle is latched and no blind retry is attempted. A caller writing an image must perform an independent final verification against the original input to catch damage to earlier batches.

A verified write synchronizes only after overwriting data, so a drive that rejects SYNCHRONIZE CACHE is reported too late. Call `requireCacheSyncSupported()` once on a fresh handle before the first write. It sends a full-device SYNCHRONIZE CACHE and throws `CacheSyncUnsupportedException` when the drive rejects the command, leaving the media unchanged.

Direct mode is optional and experimental, requires Android API 28 or higher, and needs testing and qualification across the actual host and media combination. A successful read cannot prove that writes work.

## License

Copyright (c) 2026 GPLaider.

libusboid is free software. You can redistribute it and modify it under the terms of the [GNU General Public License](LICENSE) as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version (`GPL-3.0-or-later`).

libusboid is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY, without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the [license text](LICENSE) for details.

The Gradle wrapper scripts and JAR remain under their own [license](gradle/wrapper/LICENSE) and [notice](gradle/wrapper/NOTICE).
