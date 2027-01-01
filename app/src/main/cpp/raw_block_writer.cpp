#include "raw_block_writer.h"

#include <cerrno>
#include <fcntl.h>
#include <regex>
#include <unistd.h>
#include <vector>

namespace usbforge {

bool isSafeExternalBlockDevicePath(const std::string& path) {
    // Reject internal flash, loopback, device-mapper, and partition suffixes by default.
    // External USB OTG drives are typically /dev/block/sdX (whole disk) excluding sda
    // unless verified removable via sysfs in Kotlin layer.
    static const std::regex kSafeUsbRegex(R"(^/dev/block/sd[b-z]$)");
    return std::regex_match(path, kSafeUsbRegex);
}

int writeRawBlockDevice(
    int sourceFd,
    const std::string& targetBlockPath,
    uint64_t totalBytes,
    bool dryRun
) {
    if (!isSafeExternalBlockDevicePath(targetBlockPath)) {
        return -EPERM;
    }

    if (dryRun) {
        // Simulation mode: validate source descriptor is readable and return success.
        if (sourceFd < 0 || totalBytes == 0) {
            return -EINVAL;
        }
        return 0;
    }

    int targetFd = ::open(targetBlockPath.c_str(), O_WRONLY | O_SYNC | O_CLOEXEC);
    if (targetFd < 0) {
        return -errno;
    }

    constexpr size_t kChunkSize = 4 * 1024 * 1024; // 4 MiB aligned buffer
    std::vector<uint8_t> buffer(kChunkSize);
    uint64_t writtenTotal = 0;

    if (::lseek(sourceFd, 0, SEEK_SET) < 0) {
        int err = errno;
        ::close(targetFd);
        return -err;
    }

    while (true) {
        ssize_t nRead = ::read(sourceFd, buffer.data(), buffer.size());
        if (nRead == 0) break;
        if (nRead < 0) {
            if (errno == EINTR) continue;
            int err = errno;
            ::close(targetFd);
            return -err;
        }

        size_t offset = 0;
        while (offset < static_cast<size_t>(nRead)) {
            ssize_t nWritten = ::write(targetFd, buffer.data() + offset, static_cast<size_t>(nRead) - offset);
            if (nWritten < 0) {
                if (errno == EINTR) continue;
                int err = errno;
                ::close(targetFd);
                return -err;
            }
            offset += static_cast<size_t>(nWritten);
            writtenTotal += static_cast<uint64_t>(nWritten);
        }
    }

    int syncRes = ::fsync(targetFd);
    int syncErr = errno;
    ::close(targetFd);
    if (syncRes != 0) {
        return -syncErr;
    }

    return (totalBytes == 0 || writtenTotal == totalBytes) ? 0 : -EIO;
}

} // namespace usbforge
