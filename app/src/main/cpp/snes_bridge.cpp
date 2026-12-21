// SPDX-License-Identifier: GPL-3.0-or-later
// bsnes (GPL-3.0-o-posterior) en libbsnes_libretro.so.
#include "dyn_core.h"
struct Snes { static constexpr const char* lib = "libbsnes_libretro.so"; static constexpr const char* name = "local.sfc";
    static constexpr unsigned W = 256, H = 224; static constexpr int minRom = 32768, rate = 32040; };
DYN_JNI(SnesCore, Snes)
