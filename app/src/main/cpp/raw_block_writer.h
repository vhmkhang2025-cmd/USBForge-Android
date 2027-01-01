#pragma once

#include <cstdint>
#include <string>

namespace usbforge {

// Validates that a block device path is an external removable SCSI/USB node (/dev/block/sd[b-z])
// and never points to internal storage (mmcblk, nvme, ufs, loop, dm-, boot, system).
bool isSafeExternalBlockDevicePath(const std::string& path);

// Performs a raw block write from sourceFd to targetBlockPath (requires root & non-dry-run).
// Returns 0 on success, or negative errno-like code on error.
int writeRawBlockDevice(
    int sourceFd,
    const std::string& targetBlockPath,
    uint64_t totalBytes,
    bool dryRun
);

} // namespace usbforge
