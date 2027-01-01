cmake_minimum_required(VERSION 3.22.1)
project(usbforge_native LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    usbforge_native
    SHARED
    usb_forge_jni.cpp
    sha256.cpp
    image_header.cpp
    raw_block_writer.cpp
)

find_library(log-lib log)

target_link_libraries(
    usbforge_native
    ${log-lib}
)
