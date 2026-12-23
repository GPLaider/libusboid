# Android USB BOT Compatibility & Safety Contract

Some UAS-capable NVMe bridges expose UAS on one alternate setting and USB
Bulk-Only Transport (BOT) on another. Android may bind the kernel UAS driver,
while an app still needs to select and initialize the BOT setting explicitly.

## Open Sequence

1. Select an interface with class `0x08`, subclass `0x06`, protocol `0x50`, and
   one bulk IN plus one bulk OUT endpoint.
2. Open the device and `claimInterface(force = true)` for that interface. **Hard
   failure** if claim returns false.
3. Call `setInterface()` for the selected BOT alternate setting and **inspect the
   return value**:
   - `alternateSetting != 0`: **hard failure** if `setInterface` returns false
     (non-default alt must be selected).
   - `alternateSetting == 0`: **best-effort** if `setInterface` returns false
     after a successful claim of the same interface (default BOT alt already
     claimed).
   For nonzero units, query `GET_MAX_LUN` after setting the interface and before
   reset. Require one byte in 0..15 covering the requested unit. The standalone
   probe returns null for zero or negative transfer counts and throws on malformed
   positive replies. It stops here and closes the connection. See
   [USB BOT §3.2](https://www.usb.org/sites/default/files/usbmassbulk_10.pdf).
4. Send BOT reset: `bmRequestType=0x21`, `bRequest=0xff`, `wIndex=interface.id`.
   Zero-length `controlTransfer`: **only negative results fail**; report step and
   `interfaceId`.
5. Clear endpoint halt on both endpoints: `bmRequestType=0x02`,
   `bRequest=0x01`, `wValue=0`, `wIndex=endpoint.address`. Same zero-length rule;
   report step and endpoint address on failure.
6. Run `TEST UNIT READY` (with bounded retries), then `READ CAPACITY(10)` (and
   `READ CAPACITY(16)` when `lastBlockAddress == 0xFFFFFFFF`).
7. Validate `blockSize` is a power of two in `512..65536` and that
   `(lastBlockAddress + 1) * blockSize` does not overflow signed 64-bit bytes.
8. On any initialization failure, release the claimed interface and close the
   pipe.

Current fixed or descriptor NOT READY sense with ASC 3Ah and ASCQ 00h through
04h raises `MediumNotPresentException` on open. Deferred sense does not establish
current media state. See the [T10 ASC list](https://www.t10.org/lists/asc-num.htm).
A short REQUEST SENSE ends its data phase. Trust its payload only when the CSW
passes and the residue accounts for the missing bytes. Fixed-size block commands
retain their exact completion requirements.

## Transfer & Recovery Rules

- Require exact 31-byte CBW and 13-byte CSW transfers.
- Bulk data loops terminate immediately on error (`< 0`) or zero progress (`== 0`).
- Validate the CSW signature, tag, **unsigned 32-bit residue**, and status.
- Status `PASSED` with **non-zero residue** is **not** success for block I/O;
  trigger recovery and fail with command name, residue, and CBW `dataLength`.
- On failed `dataIn` block I/O, zero the destination buffer slice before throwing.
- On a stall, phase error, or protocol failure, perform BOT reset recovery and
  clear both halts. If recovery itself fails, latch the transport as faulted
  (`TransportFaultedException` on all subsequent commands).
- Only a negative synchronous CSW return triggers a halt clear and one more
  attempt to receive the same status. A zero, partial or oversized completion
  fails immediately. A queued receive requires an exact length and FIFO identity.
  If a synchronous bulk call throws, recover the transport
  and propagate the original exception. A failed reset or halt clear during
  reset recovery blocks further commands until the handle is reopened.
- **Do not re-issue a SCSI WRITE** after an ambiguous failure: DATA OUT may
  already have completed. Throw `WriteUncertainException` and latch the handle
  until closed, reopened, and independently verified.
- Call flush() explicitly before closing after writes; treat `Illegal Request`
  with ASC/ASCQ `0x20/0x00`, `0x24/0x00`, or `0x26/0x00` as non-fatal
  unsupported flush, and fail on all other errors.

On a large device, a failed SYNCHRONIZE CACHE(16) with zero residue and
current invalid-opcode sense (05/20/00) permits one SYNCHRONIZE CACHE(10)
with zero LBA and count. This requests a whole-device flush. Cache the
selection only after success. Keep using 16-byte reads and writes. Verified
writes require successful synchronization even if both forms are unsupported.
See the [sg_sync documentation](https://linux.die.net/man/8/sg_sync).

## Sequential mode

Both writeAdaptiveVerified and explicit writeVerified(batchWrites = true) override the configured write command size. A short OUT stops the current command. An ambiguous WRITE, failed strict cache flush, or verification failure latches the disk until it is closed. Unlike ordinary flush(), writeVerified requires a successful SYNCHRONIZE CACHE. Only readTo batches small sequential reads on behalf of a sink. For readBlocks, failure in any command invalidates and clears the entire requested slice. Closing a handle alone does not flush pending writes.

The ungrouped, grouped and qualified streams keep separate session limits. Short or failed transfers and lost status never trigger a smaller replay. Only acknowledged commands feed the speed controller. Final flush and verification errors are latched. Device removal requires a new session.

## Dedicated grouped reads

On API 28 or later the grouped Android pipe can opt into a queue of two or
four outstanding IN requests within one SCSI READ. The connection is private.
A short or oversized data buffer, timeout, cancellation, failed submission
or unexpected completion faults the handle. Pending requests are cancelled
and the connection is retired. Do not try another command on it.

The status request is submitted only after all input portions completed with
their exact lengths. Both the synchronous and queued paths use the same CSW
parser. Data comparison may overlap the final status receive. Success needs
an exact byte match, a valid signature and tag, zero residue and passed status.
The caller receives the first byte offset only after a trustworthy completion.
Adaptive queue choices apply to subsequent reads only after these checks pass.
