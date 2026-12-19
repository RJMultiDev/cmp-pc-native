cmake_minimum_required(VERSION 3.21)
project(CmpLinux LANGUAGES CXX)
find_package(SDL2 2.0.18 REQUIRED)
find_package(Fontconfig REQUIRED)
set(SKIA_ROOT "" CACHE PATH "JetBrains Linux x64 Skia archive directory")
set(SKIA_LIB_DIR "${SKIA_ROOT}/out/Release-linux-x64")
if(NOT EXISTS "${SKIA_LIB_DIR}/libskia.a")
    message(FATAL_ERROR "Missing Linux x64 Skia libraries under ${SKIA_LIB_DIR}")
endif()
set(SKIKO_SOURCE "${CMAKE_CURRENT_SOURCE_DIR}/../vendor/skiko/skiko/src")
set(SKIKO_CPP "${SKIKO_SOURCE}/commonMain/cpp/common")
set(SKIKO_NATIVE_CPP "${SKIKO_SOURCE}/nativeJsMain/cpp")
file(GLOB_RECURSE sources CONFIGURE_DEPENDS
    "${SKIKO_CPP}/*.cc" "${SKIKO_CPP}/*.cpp"
    "${SKIKO_NATIVE_CPP}/*.cc" "${SKIKO_NATIVE_CPP}/*.cpp")
add_library(CmpLinux SHARED ${sources} window.cpp dates.cpp
    ../experiments/windows-compose-runtime/skia-bridge/windows_dates.cpp)
target_compile_features(CmpLinux PRIVATE cxx_std_20)
target_compile_options(CmpLinux PRIVATE -fno-rtti)
target_compile_definitions(CmpLinux PRIVATE
    NDEBUG _GLIBCXX_USE_CXX11_ABI=0 SK_BUILD_FOR_UNIX SK_ALLOW_STATIC_GLOBAL_INITIALIZERS=1
    SK_FORCE_DISTANCE_FIELD_TEXT=0 SK_GAMMA_APPLY_TO_A8 SK_GAMMA_SRGB
    SK_SCALAR_TO_FLOAT_EXCLUDED SK_SUPPORT_GPU=1 SK_GANESH SK_GL
    SK_SHAPER_HARFBUZZ_AVAILABLE SK_UNICODE_AVAILABLE SK_SHAPER_UNICODE_AVAILABLE
    SK_SUPPORT_OPENCL=0 SK_USING_THIRD_PARTY_ICU
    U_DISABLE_RENAMING=0 U_DISABLE_VERSION_SUFFIX=1 U_HAVE_LIB_SUFFIX=1 U_LIB_SUFFIX_C_NAME=_skiko)
target_include_directories(CmpLinux PRIVATE
    "${SKIKO_CPP}/include" "${SKIKO_NATIVE_CPP}"
    "${SKIA_ROOT}" "${SKIA_ROOT}/include"
    "${SKIA_ROOT}/include/core" "${SKIA_ROOT}/include/gpu"
    "${SKIA_ROOT}/include/effects" "${SKIA_ROOT}/include/pathops"
    "${SKIA_ROOT}/include/utils" "${SKIA_ROOT}/include/codec" "${SKIA_ROOT}/include/svg"
    "${SKIA_ROOT}/modules/jsonreader" "${SKIA_ROOT}/modules/skottie/include"
    "${SKIA_ROOT}/modules/skparagraph/include" "${SKIA_ROOT}/modules/skshaper/include"
    "${SKIA_ROOT}/modules/skunicode/include" "${SKIA_ROOT}/modules/sksg/include"
    "${SKIA_ROOT}/modules/svg/include" "${SKIA_ROOT}/third_party/externals/harfbuzz/src"
    "${SKIA_ROOT}/third_party/icu" "${SKIA_ROOT}/third_party/externals/icu/source/common"
    "${CMAKE_CURRENT_SOURCE_DIR}/../vendor/icu/source/i18n"
)
add_custom_command(OUTPUT "${CMAKE_CURRENT_BINARY_DIR}/libcmpicu.a"
    COMMAND "${CMAKE_OBJCOPY}" --redefine-sym uloc_getDefault_skiko=cmp_icu_default
        --redefine-sym uloc_toLanguageTag_skiko=cmp_icu_tag
        "${SKIA_LIB_DIR}/libskunicode_icu.a" "${CMAKE_CURRENT_BINARY_DIR}/libcmpicu.a"
    DEPENDS "${SKIA_LIB_DIR}/libskunicode_icu.a" VERBATIM)
add_custom_target(cmpicu DEPENDS "${CMAKE_CURRENT_BINARY_DIR}/libcmpicu.a")
add_dependencies(CmpLinux cmpicu)
target_link_directories(CmpLinux PRIVATE "${SKIA_LIB_DIR}")
target_link_options(CmpLinux PRIVATE -Wl,--no-undefined)
target_link_libraries(CmpLinux PRIVATE -Wl,--start-group
    skia skia_ganesh_ext skcms svg skparagraph skshaper skunicode_core
    "${CMAKE_CURRENT_BINARY_DIR}/libcmpicu.a" harfbuzz skresources skottie sksg jsonreader png jpeg webp webp_sse41
    zlib expat wuffs freetype2 -Wl,--end-group Fontconfig::Fontconfig SDL2::SDL2 GL)
