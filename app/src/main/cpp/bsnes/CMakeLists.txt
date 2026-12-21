# bsnes (GPL-3.0-o-posterior) como núcleo Libretro independiente. Lista de fuentes tomada de target-libretro/jni/Android.mk.
cmake_minimum_required(VERSION 3.22)
set(B ${CMAKE_CURRENT_SOURCE_DIR})
set(BS ${B}/bsnes)
set(CXX_SRC
    target-libretro/libretro.cpp target-libretro/program.cpp emulator/emulator.cpp filter/filter.cpp lzma/lzma.cpp
    sfc/interface/interface.cpp sfc/system/system.cpp sfc/controller/controller.cpp sfc/cartridge/cartridge.cpp
    sfc/memory/memory.cpp sfc/cpu/cpu.cpp sfc/smp/smp.cpp sfc/dsp/dsp.cpp sfc/ppu/ppu.cpp sfc/ppu-fast/ppu.cpp
    sfc/expansion/expansion.cpp sfc/coprocessor/coprocessor.cpp sfc/slot/slot.cpp
    processor/arm7tdmi/arm7tdmi.cpp processor/spc700/spc700.cpp processor/wdc65816/wdc65816.cpp)
list(TRANSFORM CXX_SRC PREPEND ${BS}/)
set(C_SRC apu camera display gb joypad mbc memory printer random rewind rumble save_state sgb sm83_cpu symbol_hash timing)
list(TRANSFORM C_SRC PREPEND ${BS}/gb/Core/)
list(TRANSFORM C_SRC APPEND .c)
add_library(bsnes_libretro SHARED ${CXX_SRC} ${C_SRC} ${B}/libco/libco.c)
target_include_directories(bsnes_libretro PRIVATE ${B} ${BS} ${BS}/target-libretro ${BS}/target-libretro/libretro-common/include)
target_compile_definitions(bsnes_libretro PRIVATE __LIBRETRO__ GB_INTERNAL GB_DISABLE_DEBUGGER GB_DISABLE_CHEATS PLATFORM_ANDROID GB_VERSION="0.14.7")
target_compile_options(bsnes_libretro PRIVATE -O2 -fomit-frame-pointer -w $<$<COMPILE_LANGUAGE:CXX>:-std=c++17 -frtti -fexceptions>)
target_link_options(bsnes_libretro PRIVATE -Wl,--version-script=${BS}/target-libretro/link.T)
set_target_properties(bsnes_libretro PROPERTIES PREFIX "lib" OUTPUT_NAME bsnes_libretro)
