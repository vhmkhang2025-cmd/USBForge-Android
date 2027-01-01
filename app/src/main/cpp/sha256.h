#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <string>

namespace usbforge {

class Sha256 {
public:
    Sha256();
    void update(const uint8_t* data, size_t len);
    std::array<uint8_t, 32> finalize();
    static std::string toHex(const std::array<uint8_t, 32>& digest);

private:
    void transform(const uint8_t block[64]);

    std::array<uint32_t, 8> state_{};
    uint64_t bitLen_ = 0;
    uint8_t buffer_[64]{};
    size_t bufferLen_ = 0;
};

} // namespace usbforge
