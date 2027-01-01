#include <jni.h>

#include <cstdint>
#include <fcntl.h>
#include <string>
#include <unistd.h>
#include <vector>

#include "image_header.h"
#include "raw_block_writer.h"
#include "sha256.h"

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_usbforge_bootmaker_core_NativeBridge_nativeInspectHeader(
    JNIEnv* env,
    jobject /* this */,
    jbyteArray headerBytes
) {
    if (headerBytes == nullptr) {
        return env->NewStringUTF("UNKNOWN|0|0|0|0|0");
    }
    jsize len = env->GetArrayLength(headerBytes);
    std::vector<uint8_t> buf(static_cast<size_t>(len));
    env->GetByteArrayRegion(headerBytes, 0, len, reinterpret_cast<jbyte*>(buf.data()));

    usbforge::ImageHeaderReport report = usbforge::inspectImageHeader(buf.data(), buf.size());
    std::string encoded = report.detectedKind + "|" +
                          (report.hasMbrSignature ? "1" : "0") + "|" +
                          (report.hasGptHeader ? "1" : "0") + "|" +
                          (report.hasIso9660 ? "1" : "0") + "|" +
                          (report.hasElTorito ? "1" : "0") + "|" +
                          (report.isOpticalRawBin ? "1" : "0");
    return env->NewStringUTF(encoded.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_usbforge_bootmaker_core_NativeBridge_nativeComputeSha256(
    JNIEnv* env,
    jobject /* this */,
    jint fd
) {
    if (fd < 0) {
        return env->NewStringUTF("");
    }
    if (::lseek(fd, 0, SEEK_SET) < 0) {
        return env->NewStringUTF("");
    }

    usbforge::Sha256 hasher;
    std::vector<uint8_t> buffer(1024 * 1024); // 1 MiB streaming buffer
    while (true) {
        ssize_t n = ::read(fd, buffer.data(), buffer.size());
        if (n == 0) break;
        if (n < 0) {
            if (errno == EINTR) continue;
            return env->NewStringUTF("");
        }
        hasher.update(buffer.data(), static_cast<size_t>(n));
    }

    std::string hex = usbforge::Sha256::toHex(hasher.finalize());
    return env->NewStringUTF(hex.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_usbforge_bootmaker_core_NativeBridge_nativeIsSafeBlockPath(
    JNIEnv* env,
    jobject /* this */,
    jstring path
) {
    if (path == nullptr) return JNI_FALSE;
    const char* chars = env->GetStringUTFChars(path, nullptr);
    std::string str(chars);
    env->ReleaseStringUTFChars(path, chars);
    return usbforge::isSafeExternalBlockDevicePath(str) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_usbforge_bootmaker_core_NativeBridge_nativeWriteRawImage(
    JNIEnv* env,
    jobject /* this */,
    jint sourceFd,
    jstring targetBlockPath,
    jlong totalBytes,
    jboolean dryRun
) {
    if (targetBlockPath == nullptr) return -1;
    const char* chars = env->GetStringUTFChars(targetBlockPath, nullptr);
    std::string pathStr(chars);
    env->ReleaseStringUTFChars(targetBlockPath, chars);

    return usbforge::writeRawBlockDevice(
        sourceFd,
        pathStr,
        totalBytes < 0 ? 0 : static_cast<uint64_t>(totalBytes),
        dryRun == JNI_TRUE
    );
}

} // extern "C"
