cmake_minimum_required(VERSION 3.22)
project(storm_wii_u_core LANGUAGES C CXX)

# Portable sccache auto-detection for fast incremental rebuilds
if(NOT CMAKE_C_COMPILER_LAUNCHER)
    find_program(STORM_SCCACHE_EXE sccache)
    if(STORM_SCCACHE_EXE)
        set(CMAKE_C_COMPILER_LAUNCHER "${STORM_SCCACHE_EXE}")
        set(CMAKE_CXX_COMPILER_LAUNCHER "${STORM_SCCACHE_EXE}")
    endif()
endif()


set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

option(STORM_WII_U_BUILD_TESTS "Build desktop smoke test executable" ON)

set(CEMU_SOURCE_DIR "F:/STORM ALL PROJECTS/WORK/wave_c_cores/SSimco_Cemu" CACHE PATH "Path to SSimco_Cemu source")
if(ANDROID)
    set(CEMU_HEADLESS_BUILD_DIR "F:/STORM ALL PROJECTS/WORK/wave_c_builds/wiiu/android_arm64_headless" CACHE PATH "Path to headless Cemu build")
    set(CEMU_VCPKG_TRIPLET "arm64-android")
else()
    set(CEMU_HEADLESS_BUILD_DIR "F:/STORM ALL PROJECTS/WORK/wave_c_builds/wiiu/win64_headless" CACHE PATH "Path to headless Cemu build")
    set(CEMU_VCPKG_TRIPLET "x64-windows-static")
endif()

set(CEMU_VCPKG_DIR "${CEMU_HEADLESS_BUILD_DIR}/vcpkg_installed/${CEMU_VCPKG_TRIPLET}")

if(MSVC)
    add_compile_options(/utf-8 /MP2 /EHsc /fp:precise /wd4244 /wd4267 /wd4146 /wd4996 /wd4068)
    add_compile_definitions(_CRT_SECURE_NO_WARNINGS NOMINMAX WIN32_LEAN_AND_MEAN CURL_STATICLIB HAS_CUBEB=1 HAS_DIRECTINPUT VK_NO_PROTOTYPES)
else()
    add_compile_definitions(HAS_CUBEB=1 VK_NO_PROTOTYPES)
endif()

# RetroAchievements rcheevos static library
file(GLOB_RECURSE RCHEEVOS_SRC
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/api/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/hash/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/runtime/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/util/*.c"
)

add_library(storm_rcheevos STATIC ${RCHEEVOS_SRC})
target_include_directories(storm_rcheevos PUBLIC
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src"
)
target_compile_definitions(storm_rcheevos PRIVATE RC_DISABLE_LUA RC_HASH_NO_DISC RC_HASH_NO_ENCRYPTED)
if(MSVC)
    set_property(TARGET storm_rcheevos PROPERTY MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
endif()

set(STORM_WII_U_SOURCES
    src/HeadlessWindowSystem.cpp
    src/storm_wii_u_core.cpp
    src/storm_drc_bridge.cpp
    src/storm_audio_dsp.cpp
    src/storm_cheats.cpp
    src/storm_color_lut.cpp
    src/storm_compiler.cpp
    src/storm_mem_search.cpp
    src/storm_netplay_transport.cpp
    src/storm_patcher.cpp
    src/storm_ra_runtime.cpp
    src/storm_rewind.cpp
    src/storm_upscaler.cpp
)

if(ANDROID)
    list(APPEND STORM_WII_U_SOURCES
        jni/storm_wii_u_jni.cpp
        jni/storm_adpf.cpp
        jni/storm_cpu_policy.cpp
        jni/storm_gles3_renderer.cpp
        jni/storm_librashader.cpp
        jni/storm_slang_previewer.cpp
        jni/storm_oboe_audio.cpp
        jni/storm_vulkan_renderer.cpp
    )
    add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/third_party/oboe" "${CMAKE_CURRENT_BINARY_DIR}/oboe_build" EXCLUDE_FROM_ALL)
endif()

add_library(storm_wii_u_core SHARED ${STORM_WII_U_SOURCES})

target_include_directories(storm_wii_u_core
    PUBLIC
        "${CMAKE_CURRENT_SOURCE_DIR}/include"
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/librashader"
        "${CEMU_SOURCE_DIR}/src"
        "${CEMU_SOURCE_DIR}/src/gui/interface"
        "${CEMU_SOURCE_DIR}/dependencies/imgui"
        "${CEMU_SOURCE_DIR}/dependencies/Vulkan-Headers/include"
        "${CEMU_SOURCE_DIR}/dependencies/ZArchive/include"
        "${CEMU_SOURCE_DIR}/dependencies/cubeb/include"
        "${CEMU_VCPKG_DIR}/include"
)

target_compile_definitions(storm_wii_u_core PRIVATE
    STORM_WII_U_EXPORTS
    FMT_HEADER_ONLY=1
    FMT_USE_GRISU=1
)

if(MSVC)
    set_property(TARGET storm_wii_u_core PROPERTY MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
    target_compile_options(storm_wii_u_core PRIVATE /O2 /Oi /Ot)
endif()

# Collect Cemu built archives + vcpkg archives
set(CEMU_LIB_PREFIX "${CMAKE_STATIC_LIBRARY_PREFIX}")
set(CEMU_LIB_SUFFIX "${CMAKE_STATIC_LIBRARY_SUFFIX}")
set(CEMU_LIBS
    "${CEMU_HEADLESS_BUILD_DIR}/src/Cafe/${CEMU_LIB_PREFIX}CemuCafe${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/Cemu/${CEMU_LIB_PREFIX}CemuComponents${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/config/${CEMU_LIB_PREFIX}CemuConfig${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/input/${CEMU_LIB_PREFIX}CemuInput${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/audio/${CEMU_LIB_PREFIX}CemuAudio${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/util/${CEMU_LIB_PREFIX}CemuUtil${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/resource/${CEMU_LIB_PREFIX}CemuResource${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/imgui/${CEMU_LIB_PREFIX}imguiImpl${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/src/Common/${CEMU_LIB_PREFIX}CemuCommon${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/dependencies/ZArchive/${CEMU_LIB_PREFIX}zarchive${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/dependencies/ih264d/${CEMU_LIB_PREFIX}ih264d${CEMU_LIB_SUFFIX}"
    "${CEMU_HEADLESS_BUILD_DIR}/dependencies/cubeb/${CEMU_LIB_PREFIX}cubeb${CEMU_LIB_SUFFIX}"
)

file(GLOB VCPKG_LIBS "${CEMU_VCPKG_DIR}/lib/*${CEMU_LIB_SUFFIX}")

if(ANDROID)
    if(CMAKE_SYSTEM_PROCESSOR MATCHES "(aarch64)|(AARCH64)|(arm64)|(ARM64)")
        file(GLOB_RECURSE ADRENOTOOLS_LIB "${CEMU_HEADLESS_BUILD_DIR}/dependencies/libadrenotools/*.a")
        file(GLOB_RECURSE XBYAK_A64_LIB "${CEMU_HEADLESS_BUILD_DIR}/dependencies/xbyak_aarch64/*.a" "${CEMU_HEADLESS_BUILD_DIR}/lib/*.a")
        if(ADRENOTOOLS_LIB)
            target_include_directories(storm_wii_u_core PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/third_party/libadrenotools/include")
            target_compile_definitions(storm_wii_u_core PRIVATE STORM_HAS_ADRENOTOOLS=1)
        endif()
    endif()
    target_link_libraries(storm_wii_u_core PRIVATE
        -Wl,--start-group
        ${CEMU_LIBS}
        ${VCPKG_LIBS}
        ${ADRENOTOOLS_LIB}
        ${XBYAK_A64_LIB}
        storm_rcheevos
        -Wl,--end-group
        oboe
        android
        log
        GLESv3
        EGL
        z
        OpenSLES
    )
else()
    target_link_libraries(storm_wii_u_core PRIVATE
        ${CEMU_LIBS}
        ${VCPKG_LIBS}
        storm_rcheevos
        ws2_32
        iphlpapi
        winmm
        dsound
        dxguid
        dinput8
        xinput
        dxgi
        d3d11
        opengl32
        crypt32
        bcrypt
        wldap32
        normaliz
        secur32
        dbghelp
        setupapi
        shlwapi
        ole32
        oleaut32
        uuid
        advapi32
        user32
        gdi32
        shell32
    )
endif()

if(STORM_WII_U_BUILD_TESTS AND NOT ANDROID)
    add_executable(core_smoke_test tests/core_smoke_test.cpp)
    target_include_directories(core_smoke_test PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
    )
    target_link_libraries(core_smoke_test PRIVATE storm_wii_u_core ws2_32)
    if(MSVC)
        set_property(TARGET core_smoke_test PROPERTY MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
    endif()
endif()

if(MSVC)
    target_compile_options(storm_wii_u_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:/Gy>)
    target_link_options(storm_wii_u_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:/OPT:REF> $<$<NOT:$<CONFIG:Debug>>:/OPT:ICF>)
else()
    target_compile_options(storm_wii_u_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-ffunction-sections> $<$<NOT:$<CONFIG:Debug>>:-fdata-sections>)
    target_link_options(storm_wii_u_core PRIVATE $<$<NOT:$<CONFIG:Debug>>:-Wl,--gc-sections>)
endif()
