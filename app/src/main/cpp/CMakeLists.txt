cmake_minimum_required(VERSION 3.22)
project(omnideck LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 17)
set(GB gearboy)
set(RETRO ${GB}/platforms/libretro)
set(MINIZ ${GB}/platforms/shared/dependencies/miniz)
file(GLOB GB_SOURCES CONFIGURE_DEPENDS ${GB}/src/*.cpp ${GB}/src/audio/*.cpp ${RETRO}/*.cpp)
add_library(omnideck SHARED bridge.cpp mgba_bridge.cpp nes_bridge.cpp snes_bridge.cpp md_bridge.cpp ps1_bridge.cpp smsplus_bridge.cpp ${GB_SOURCES} ${MINIZ}/miniz.c)
target_include_directories(omnideck PRIVATE ${GB}/src ${RETRO} ${MINIZ})
target_compile_definitions(omnideck PRIVATE HAVE_STDINT_H HAVE_INTTYPES_H __LIBRETRO__
    GEARBOY_DISABLE_DISASSEMBLER GEARBOY_DISABLE_VGMRECORDER)
target_compile_options(omnideck PRIVATE -O2 -fvisibility=hidden)
target_link_libraries(omnideck log jnigraphics dl)

# mGBA (MPL-2.0) como núcleo Libretro independiente, cargado por mgba_bridge.cpp.
foreach(flag BUILD_LIBRETRO BUILD_STATIC DISABLE_DEPS USE_MINIZIP)
    set(${flag} ON CACHE BOOL "" FORCE)
endforeach()
foreach(flag BUILD_QT BUILD_SDL BUILD_SHARED BUILD_GL BUILD_GLES2 BUILD_GLES3 BUILD_EXAMPLE BUILD_TEST BUILD_SUITE BUILD_PERF
        BUILD_HEADLESS USE_FFMPEG USE_ZLIB USE_PNG USE_LIBZIP USE_SQLITE3 USE_LUA USE_EPOXY USE_DISCORD_RPC USE_EDITLINE
        ENABLE_SCRIPTING USE_LZMA USE_ELF)
    set(${flag} OFF CACHE BOOL "" FORCE)
endforeach()
add_subdirectory(mgba mgba)
set_target_properties(mgba_libretro PROPERTIES PREFIX "lib" OUTPUT_NAME mgba_libretro)
add_dependencies(omnideck mgba_libretro)
# FCEUmm como núcleo Libretro independiente, cargado por nes_bridge.cpp.
add_subdirectory(fceumm fceumm)
add_dependencies(omnideck fceumm_libretro)
# bsnes como núcleo Libretro independiente, cargado por snes_bridge.cpp.
add_subdirectory(bsnes bsnes)
add_dependencies(omnideck bsnes_libretro)
# ClownMDEmu como núcleo Libretro independiente, cargado por md_bridge.cpp.
add_subdirectory(clownmdemu clownmdemu)
add_dependencies(omnideck clownmdemu_libretro)
# PCSX ReARMed como núcleo Libretro independiente, cargado por ps1_bridge.cpp.
add_subdirectory(pcsx_rearmed pcsx_rearmed)
add_dependencies(omnideck pcsx_rearmed_libretro)
add_subdirectory(smsplus smsplus)
add_dependencies(omnideck smsplus_libretro)
