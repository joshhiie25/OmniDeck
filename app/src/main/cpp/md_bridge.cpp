// SPDX-License-Identifier: GPL-3.0-or-later
// ClownMDEmu (AGPL-3.0-o-posterior) en libclownmdemu_libretro.so.
#include "dyn_core.h"
struct Md { static constexpr const char* lib = "libclownmdemu_libretro.so"; static constexpr const char* name = "local.md";
    static constexpr unsigned W = 320, H = 224; static constexpr int minRom = 512, rate = 44100; };
DYN_JNI(MdCore, Md)
