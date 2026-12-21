# ClownMDEmu (AGPL-3.0-o-posterior) como núcleo Libretro independiente, compilado como un único archivo (unity build).
cmake_minimum_required(VERSION 3.22)
add_library(clownmdemu_libretro SHARED unity.c)
target_include_directories(clownmdemu_libretro PRIVATE libretro-common/include)
target_compile_definitions(clownmdemu_libretro PRIVATE __LIBRETRO__)
target_compile_options(clownmdemu_libretro PRIVATE -O2 -w -fvisibility=default)
set_target_properties(clownmdemu_libretro PROPERTIES PREFIX "lib" OUTPUT_NAME clownmdemu_libretro C_STANDARD 99)
