#pragma once

#include <cstddef>
#include <cstdint>
#include <string>

namespace usbforge {

struct ImageHeaderReport {
    bool hasMbrSignature = false;
    bool hasGptHeader = false;
    bool hasIso9660 = false;
    bool hasElTorito = false;
    bool isOpticalRawBin = false;
    std::string detectedKind;
};

ImageHeaderReport inspectImageHeader(const uint8_t* header, size_t size);

} // namespace usbforge
