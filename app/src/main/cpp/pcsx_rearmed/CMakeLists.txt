# PCSX ReARMed (GPL-2.0-o-posterior en los archivos usados; lightrec LGPL-2.1+) como núcleo Libretro independiente.
# Traducción de jni/Android.mk del proyecto original; se carga con dlopen desde ps1_bridge.cpp.
cmake_minimum_required(VERSION 3.22)
enable_language(ASM)
set(R ${CMAKE_CURRENT_SOURCE_DIR})
set(CORE ${R}/libpcsxcore)
set(SPU ${R}/plugins/dfsound)
set(GPU ${R}/plugins/gpulib)
set(NEON ${R}/plugins/gpu_neon)
set(DYN ${CORE}/new_dynarec)
set(DEPS ${R}/deps)
set(LRC ${DEPS}/libretro-common)
set(LCHDR ${DEPS}/libchdr)
set(LZMA ${LCHDR}/deps/lzma-26.02)
set(ZSTD ${LCHDR}/deps/zstd-1.5.7)
file(WRITE ${R}/include/revision.h "#define REV \"omnideck\"\n")

set(SRC
    ${CORE}/cdriso.c ${CORE}/cdrom.c ${CORE}/cdrom-async.c ${CORE}/cheat.c ${CORE}/database.c ${CORE}/decode_xa.c
    ${CORE}/mdec.c ${CORE}/misc.c ${CORE}/pad.c ${CORE}/plugins.c ${CORE}/ppf.c ${CORE}/psxbios.c ${CORE}/psxcommon.c
    ${CORE}/psxcounters.c ${CORE}/psxdma.c ${CORE}/psxevents.c ${CORE}/psxhw.c ${CORE}/psxinterpreter.c ${CORE}/psxmem.c
    ${CORE}/r3000a.c ${CORE}/sio.c ${CORE}/spu.c ${CORE}/gpu.c ${CORE}/gte.c ${CORE}/gte_nf.c ${CORE}/gte_divider.c
    ${SPU}/dma.c ${SPU}/freeze.c ${SPU}/registers.c ${SPU}/spu.c ${SPU}/out.c ${SPU}/nullsnd.c
    ${GPU}/gpu.c ${GPU}/prim.c ${GPU}/vout_pl.c ${GPU}/gpu_async.c
    ${R}/plugins/cdrcimg/cdrcimg.c
    ${R}/frontend/main.c ${R}/frontend/plugin.c ${R}/frontend/cspace.c ${R}/frontend/libretro.c
    ${R}/frontend/pcsxr-threads.c ${LRC}/features/features_cpu.c
    ${LCHDR}/src/libchdr_bitstream.c ${LCHDR}/src/libchdr_cdrom.c ${LCHDR}/src/libchdr_chd.c ${LCHDR}/src/libchdr_codec_cdfl.c
    ${LCHDR}/src/libchdr_codec_cdlz.c ${LCHDR}/src/libchdr_codec_cdzl.c ${LCHDR}/src/libchdr_codec_cdzs.c
    ${LCHDR}/src/libchdr_codec_flac.c ${LCHDR}/src/libchdr_codec_huff.c ${LCHDR}/src/libchdr_codec_lzma.c
    ${LCHDR}/src/libchdr_codec_zlib.c ${LCHDR}/src/libchdr_codec_zstd.c ${LCHDR}/src/libchdr_flac.c ${LCHDR}/src/libchdr_huffman.c
    ${LZMA}/src/LzmaDec.c ${ZSTD}/zstddeclib.c
    ${LRC}/compat/compat_posix_string.c ${LRC}/compat/fopen_utf8.c ${LRC}/compat/compat_strl.c ${LRC}/encodings/encoding_utf.c
    ${LRC}/file/file_path.c ${LRC}/file/file_path_io.c ${LRC}/file/retro_dirent.c ${LRC}/streams/file_stream.c
    ${LRC}/streams/file_stream_transforms.c ${LRC}/string/stdstring.c ${LRC}/string/rstrtod.c ${LRC}/time/rtime.c
    ${LRC}/vfs/vfs_implementation.c
    ${DYN}/emu_if.c)

set(FLAGS -ffast-math -DHAVE_LIBRETRO -DNO_FRONTEND -DANDROID -DREARMED -DP_HAVE_MMAP=1 -DP_HAVE_PTHREAD=1 -DP_HAVE_POSIX_MEMALIGN=1
    -DHAVE_CHD -DCHDR_SYSTEM_ZLIB -DUSE_LIBRETRO_VFS -DUSE_ASYNC_CDROM -DUSE_ASYNC_GPU -DUSE_ASYNC_SPU -DHAVE_RTHREADS
    -DLIGHTREC_CUSTOM_MAP=0 -DLIGHTREC_ENABLE_THREADED_COMPILER=0 -DLIGHTREC_ENABLE_DISASSEMBLER=0 -DLIGHTREC_NO_DEBUG=1
    -DNEON_BUILD -DTEXTURE_CACHE_4BPP -DTEXTURE_CACHE_8BPP -DGPU_NEON)
set(INC ${R}/include ${LCHDR}/include ${LZMA}/include ${ZSTD} ${LRC}/include)

if(ANDROID_ABI STREQUAL "arm64-v8a" OR ANDROID_ABI STREQUAL "armeabi-v7a")
    list(APPEND SRC ${DYN}/new_dynarec.c ${DYN}/pcsxmem.c)
    list(APPEND FLAGS -DNDRC_THREAD)
    if(ANDROID_ABI STREQUAL "arm64-v8a")
        list(APPEND SRC ${CORE}/gte_arm64.S ${CORE}/gte_nf_arm64.S ${DYN}/linkage_arm64.S ${NEON}/psx_gpu/psx_gpu_arm64_neon.S
            ${LZMA}/Asm/arm64/LzmaDecOpt.S)
        list(APPEND FLAGS -DZ7_LZMA_DEC_OPT)
    else()
        list(APPEND SRC ${CORE}/gte_arm.S ${CORE}/gte_nf_arm.S ${SPU}/arm_utils.S ${DYN}/linkage_arm.S ${NEON}/psx_gpu/psx_gpu_arm_neon.S
            ${CORE}/gte_neon.S ${CORE}/gte_nf_neon.S ${R}/frontend/cspace_neon.S)
        list(APPEND FLAGS -DHAVE_bgr555_to_rgb565 -DHAVE_bgr888_to_x -marm -mfpu=neon)
    endif()
else()
    # x86_64: lightrec (LGPL-2.1+) con GNU lightning
    list(APPEND FLAGS -DLIGHTREC -DLIGHTREC_STATIC -DLIGHTREC_CODE_INV=0 -DSIMD_BUILD -Wno-initializer-overrides -mssse3)
    list(APPEND INC ${DEPS}/lightning/include ${DEPS}/lightrec ${DEPS}/lightrec/tlsf ${R}/include/lightning ${R}/include/lightrec)
    set(LR ${DEPS}/lightrec)
    list(APPEND SRC ${LR}/blockcache.c ${LR}/constprop.c ${LR}/disassembler.c ${LR}/emitter.c ${LR}/interpreter.c ${LR}/lightrec.c
        ${LR}/memmanager.c ${LR}/optimizer.c ${LR}/regcache.c ${LR}/recompiler.c ${LR}/reaper.c ${LR}/tlsf/tlsf.c
        ${DEPS}/lightning/lib/jit_disasm.c ${DEPS}/lightning/lib/jit_memory.c ${DEPS}/lightning/lib/jit_names.c
        ${DEPS}/lightning/lib/jit_note.c ${DEPS}/lightning/lib/jit_print.c ${DEPS}/lightning/lib/jit_size.c
        ${DEPS}/lightning/lib/lightning.c ${CORE}/lightrec/plugin.c ${NEON}/psx_gpu/psx_gpu_simd.c)
endif()
list(APPEND SRC ${NEON}/psx_gpu_if.c)

add_library(pcsx_rearmed_libretro SHARED ${SRC})
target_include_directories(pcsx_rearmed_libretro PRIVATE ${INC})
target_compile_options(pcsx_rearmed_libretro PRIVATE ${FLAGS} -O2 -w -fno-strict-aliasing)
target_link_options(pcsx_rearmed_libretro PRIVATE -Wl,-version-script=${R}/frontend/libretro-version-script -Wl,--gc-sections)
target_link_libraries(pcsx_rearmed_libretro z log)
set_target_properties(pcsx_rearmed_libretro PROPERTIES PREFIX "lib" OUTPUT_NAME pcsx_rearmed_libretro)
