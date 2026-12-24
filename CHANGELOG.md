# Changelog

## 1.0.0

First public release.

- Published to Maven Central as `io.github.gplaider:libusboid-core:1.0.0` and
  `io.github.gplaider:libusboid-android:1.0.0`.
- Kotlin USB Mass Storage Bulk-Only Transport / SCSI block device library for
  Android USB Host and the JVM: discovery, interface claim, 10- and 16-byte
  block I/O, READ CAPACITY(10/16), and large (>2 TiB) drive addressing.
- Low-level SCSI pass-through (SAT ATA and NVMe bridge health commands).
- Strict 13-byte CSW validation, BOT reset recovery, and write-uncertainty
  latching: a failed write throws `WriteUncertainException` and latches the
  handle instead of replaying data.
- Verified writes (`writeVerifiedBatch`, direct pages, streaming) that
  synchronize the device cache and compare every written byte.
- Cache-sync preflight `requireCacheSyncSupported()` with
  `CacheSyncUnsupportedException`, so a drive that rejects
  `SYNCHRONIZE CACHE` is refused before any data changes.
- Adaptive and queued readback, qualified streaming modes, high-LBA checks,
  multi-LUN probing, and an Android host module over Android's USB API
  (no root, no native code).
- Pure-JVM fault-injection test suite: 413 tests.
