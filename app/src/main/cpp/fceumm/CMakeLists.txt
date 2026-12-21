# FCEUmm (GPL-2.0-o-posterior en casi todos sus archivos) como núcleo Libretro independiente.
cmake_minimum_required(VERSION 3.22)
set(SRC ${CMAKE_CURRENT_SOURCE_DIR}/src)
set(COMM ${SRC}/drivers/libretro/libretro-common)
file(GLOB BOARDS CONFIGURE_DEPENDS ${SRC}/boards/*.c ${SRC}/input/*.c)
set(CORE
    drivers/libretro/libretro.c drivers/libretro/libretro_dipswitch.c cart.c cheat.c crc32.c fceu-endian.c
    fceu-memory.c fceu.c fds.c fds_apu.c file.c filter.c general.c input.c md5.c nsf.c palette.c ppu.c sound.c
    state.c video.c vsuni.c ines.c unif.c x6502.c)
list(TRANSFORM CORE PREPEND ${SRC}/)
set(COMMON_SOURCES
    compat/compat_posix_string.c compat/compat_snprintf.c compat/compat_strcasestr.c compat/compat_strl.c
    compat/fopen_utf8.c encodings/encoding_utf.c file/file_path.c file/file_path_io.c streams/file_stream.c
    streams/file_stream_transforms.c string/stdstring.c time/rtime.c vfs/vfs_implementation.c)
list(TRANSFORM COMMON_SOURCES PREPEND ${COMM}/)
add_library(fceumm_libretro SHARED ${BOARDS} ${CORE} ${COMMON_SOURCES})
target_include_directories(fceumm_libretro PRIVATE ${SRC}/drivers/libretro ${COMM}/include ${SRC} ${SRC}/input ${SRC}/boards)
target_compile_definitions(fceumm_libretro PRIVATE __LIBRETRO__ PATH_MAX=1024 FCEU_VERSION_NUMERIC=9900
    FRONTEND_SUPPORTS_RGB565 LSB_FIRST LOCAL_LE=1 HAVE_ASPRINTF)
target_compile_options(fceumm_libretro PRIVATE -O2 -w -fvisibility=default)
set_target_properties(fceumm_libretro PROPERTIES PREFIX "lib" OUTPUT_NAME fceumm_libretro)
