cmake_minimum_required(VERSION 3.22.1)
project(gbastudio_native LANGUAGES C CXX)

add_library(gbastudio_native SHARED
    AudioEngine.cpp
    LibretroCore.cpp
    GbaAdaptiveHaptics.cpp
    GbaLayerExtractor.cpp
    GbaRenderer.cpp
    jni_bridge.cpp
)

target_compile_options(gbastudio_native PRIVATE
    -O3
    -Wall
    -Wextra
    -Wno-unused-parameter
)

find_library(log-lib log)
find_library(android-lib android)
find_library(glesv3-lib GLESv3)
find_library(egl-lib EGL)
find_library(aaudio-lib aaudio)
find_library(z-lib z)

target_link_libraries(gbastudio_native
    ${log-lib}
    ${android-lib}
    ${glesv3-lib}
    ${egl-lib}
    ${aaudio-lib}
    ${z-lib}
    dl
)
