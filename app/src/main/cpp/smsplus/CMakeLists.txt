set(SRC ${CMAKE_CURRENT_SOURCE_DIR}/source)
set(PORT ${SRC}/ports/libretro)
set(COMMON ${PORT}/libretro-common)
add_library(smsplus_libretro SHARED
    ${SRC}/loadrom.c ${SRC}/memz80.c ${SRC}/pio.c ${SRC}/render.c
    ${SRC}/sms.c ${SRC}/system.c ${SRC}/tms.c ${SRC}/vdp.c
    ${SRC}/cpu_cores/z80/z80.c
    ${SRC}/sound/fmintf.c ${SRC}/sound/sound.c ${SRC}/sound/ym2413.c
    ${SRC}/sound/crabemu_sn76489/sn76489.c
    ${PORT}/smsplus_libretro.c ${COMMON}/streams/memory_stream.c)
target_include_directories(smsplus_libretro PRIVATE
    ${SRC} ${SRC}/cpu_cores/z80 ${SRC}/sound ${SRC}/sound/crabemu_sn76489
    ${PORT} ${COMMON}/include)
target_compile_definitions(smsplus_libretro PRIVATE __LIBRETRO__ ALIGN_DWORD LSB_FIRST USE_Z80 NOZIP_SUPPORT)
target_compile_options(smsplus_libretro PRIVATE -O2)
target_link_libraries(smsplus_libretro m)
