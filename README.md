# USB Forge / BootMaker Android

Ứng dụng Android (Kotlin + Jetpack Compose Material 3 + C++20 NDK/JNI) cho phép kết nối USB Type-C OTG để kiểm tra, chuẩn bị và tạo USB boot từ file `.iso`, `.img`, `.bin`, đồng thời tải trực tiếp ISO từ danh mục JSON.

> **Cờ an toàn mặc định (MVP)**: `BuildConfig.DRY_RUN_WRITE = true`
> Mặc định mọi thao tác ghi/verify chạy ở chế độ mô phỏng an toàn, không ghi đè sector thật trên phần cứng.

## 1. Sơ đồ thư mục

```text
USBForge/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties                  (usbforge.enableNative=false|true)
├── local.properties
└── app/
    ├── build.gradle.kts               (Compose M3, WorkManager, Serialization, NDK CMake)
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── assets/os_catalog.json (Danh mục ISO fallback cục bộ)
        │   ├── cpp/                   (Tầng Native C++20 qua JNI)
        │   │   ├── CMakeLists.txt
        │   │   ├── usb_forge_jni.cpp
        │   │   ├── sha256.h / sha256.cpp
        │   │   ├── image_header.h / image_header.cpp
        │   │   └── raw_block_writer.h / raw_block_writer.cpp
        │   ├── java/com/usbforge/bootmaker/
        │   │   ├── UsbForgeApp.kt
        │   │   ├── MainActivity.kt
        │   │   ├── model/Models.kt
        │   │   ├── core/
        │   │   │   ├── AppConfig.kt
        │   │   │   ├── NativeBridge.kt
        │   │   │   ├── UsbStorageManager.kt
        │   │   │   ├── ImageInspector.kt
        │   │   │   ├── IsoDownloadManager.kt
        │   │   │   ├── WriteEngine.kt
        │   │   │   └── LogStore.kt
        │   │   ├── service/
        │   │   │   ├── FlashForegroundService.kt
        │   │   │   └── FlashWorker.kt
        │   │   └── ui/
        │   │       ├── UsbForgeRoot.kt (Adaptive: Phone BottomBar / Tablet Rail + Master-Detail)
        │   │       ├── state/MainViewModel.kt
        │   │       ├── theme/ (Color, Type, Theme)
        │   │       ├── components/ (PhaseStepper, SpeedSparkline, ConfirmFlashDialog, PermissionGuardSheet)
        │   │       └── screens/ (FlashScreen, OsStoreScreen, FilesScreen, LogsScreen)
        │   └── res/
        └── test/java/com/usbforge/bootmaker/
            ├── ImageInspectorTest.kt
            ├── UsbStorageManagerTest.kt
            ├── LogStoreTest.kt
            └── WriteEngineTest.kt
```

## 2. Ranh giới Kotlin vs Native (C++20 / JNI)

- **Kotlin / Android layer**: UI Jetpack Compose adaptive, WorkManager + Foreground Service (WakeLock, Notification), Storage Access Framework (SAF), quản lý danh mục/tải ISO (HTTP Range resume), phát hiện USB Type-C OTG (`UsbManager`), log ring buffer, và điều phối xác nhận 2 bước.
- **Native C++20 layer (`libusbforge_native.so`)**:
  - `sha256.cpp`: Băm SHA-256 streaming buffer lớn (1 MiB) không phụ thuộc thư viện ngoài.
  - `image_header.cpp`: Phân tích chữ ký nhị phân tốc độ cao (ISO-9660 `CD001`, El Torito, MBR `0x55AA`, GPT `EFI PART`, sync Mode1/Mode2 của `.bin` đĩa quang).
  - `raw_block_writer.cpp`: Ràng buộc regex an toàn chỉ cho phép `/dev/block/sd[b-z]` (khóa cứng `mmcblk`, `nvme`, `loop`, `dm-`, `sda`), ghi sector tuần tự với `O_SYNC` + `fsync`, hỗ trợ cờ `dryRun`.
- **Fallback an toàn**: `NativeBridge` tự động dùng triển khai Kotlin thuần khi biên dịch với `usbforge.enableNative=false` (chưa cài NDK) hoặc khi chạy JVM Unit Tests.

## 3. Hướng dẫn build APK / AAB & chạy test

### Yêu cầu
- JDK 17+ (đã test cấu hình với OpenJDK 21)
- Android SDK Platform 35, Build-Tools 35.0.0
- (Tuỳ chọn) Android NDK r26+ và CMake 3.22.1 khi bật `-Pusbforge.enableNative=true`

### Lệnh build & test
```bash
# Chạy unit test (không cần NDK)
gradle testDebugUnitTest

# Build APK debug (chế độ an toàn DRY_RUN_WRITE = true)
gradle assembleDebug

# Build APK debug kèm thư viện C++ NDK
gradle assembleDebug -Pusbforge.enableNative=true

# Build AAB release (mặc định vẫn giữ DRY_RUN_WRITE = true cho MVP)
gradle bundleRelease

# Build release cho phép ghi raw thật trên máy đã root (cần xác nhận kỹ)
gradle bundleRelease -Pusbforge.enableNative=true -PallowRawWrite=true
```

## 4. Checklist kiểm thử thực tế

- [ ] **Non-Root device**: App nhận diện USB Type-C OTG (VID/PID), hiển thị rõ `Limited · Non-Root Mode`, chặn ghi raw block và mở sheet giải thích quyền.
- [ ] **Rooted device**: App chuyển sang `Root Ready · Raw Block Mode`, ẩn toàn bộ `mmcblk`/`nvme`/`dm-`/`loop`/`sda`, chỉ cho chọn USB removable `/dev/block/sd[b-z]`.
- [ ] **Rút USB giữa chừng**: `BroadcastReceiver` bắt `ACTION_USB_DEVICE_DETACHED`, không crash UI, cập nhật trạng thái an toàn và ghi cảnh báo `[WARN]` vào Logs.
- [ ] **Thiếu dung lượng trước khi tải**: `IsoDownloadManager` kiểm tra `StatFs` + 256 MiB headroom và từ chối tải kèm thông báo rõ.
- [ ] **File SHA-256 sai**: `ImageInspector` gắn badge `Mismatch` (crimson) và ghi log `[ERR]` kèm prefix expected/actual.
- [ ] **File > 4 GB nhắm tới FAT32**: Inline warning banner amber hiện ngay trên Source Card và Partition Config Card.
- [ ] **File `.bin` đĩa quang + `.cue`**: Cảnh báo rõ `.bin` CD/DVD không boot trực tiếp qua USB và hiển thị tên file `.cue` đi kèm.
- [ ] **Xác nhận 2 bước**: Phải kéo slide >= 95% hoặc nhập đúng nhãn USB **và** chờ hết đếm ngược 3 giây mới mở khóa nút Flash.
- [ ] **Pause / Resume / Cancel**: Khi hủy, `WriteEngine` dọn sạch file `.tmp`/`.stage` và dừng Foreground Service + giải phóng WakeLock.
- [ ] **Responsive Phone / Tablet**: Phone dùng Bottom Bar 4 tab; Tablet Expanded dùng Navigation Rail + Master-Detail 2 cột.
