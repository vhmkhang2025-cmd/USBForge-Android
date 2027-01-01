#include "image_header.h"

#include <cstring>

namespace usbforge {

namespace {
constexpr uint8_t kOpticalSync[12] = {
    0x00, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF,
    0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0x00
};

bool matchesAt(const uint8_t* buf, size_t size, size_t offset, const char* sig, size_t sigLen) {
    if (offset + sigLen > size) return false;
    return std::memcmp(buf + offset, sig, sigLen) == 0;
}
} // namespace

ImageHeaderReport inspectImageHeader(const uint8_t* header, size_t size) {
    ImageHeaderReport report;
    if (!header || size < 16) {
        report.detectedKind = "UNKNOWN";
        return report;
    }

    // Raw CD/DVD .bin sector sync pattern (2352-byte Mode1/Mode2)
    if (size >= 16 && std::memcmp(header, kOpticalSync, sizeof(kOpticalSync)) == 0) {
        report.isOpticalRawBin = true;
    }

    // MBR / isohybrid signature at offset 510
    if (size >= 512 && header[510] == 0x55 && header[511] == 0xAA) {
        report.hasMbrSignature = true;
    }

    // GPT header magic at LBA 1 (offset 512)
    if (matchesAt(header, size, 512, "EFI PART", 8)) {
        report.hasGptHeader = true;
    }

    // ISO-9660 Primary Volume Descriptor at sector 16 (offset 32768 + 1 = 32769)
    if (matchesAt(header, size, 32769, "CD001", 5)) {
        report.hasIso9660 = true;
    }

    // El Torito Boot Record Volume Descriptor at sector 17 (offset 34816 + 7 = 34823)
    if (matchesAt(header, size, 34823, "EL TORITO SPECIFICATION", 23)) {
        report.hasElTorito = true;
    }

    if (report.isOpticalRawBin) {
        report.detectedKind = "OPTICAL_BIN";
    } else if (report.hasIso9660 && (report.hasMbrSignature || report.hasGptHeader)) {
        report.detectedKind = "LINUX_HYBRID_ISO";
    } else if (report.hasIso9660 && report.hasElTorito) {
        report.detectedKind = "BOOTABLE_ISO_9660";
    } else if (report.hasGptHeader || report.hasMbrSignature) {
        report.detectedKind = "RAW_DISK_IMG";
    } else if (report.hasIso9660) {
        report.detectedKind = "DATA_ISO";
    } else {
        report.detectedKind = "UNKNOWN";
    }

    return report;
}

} // namespace usbforge
