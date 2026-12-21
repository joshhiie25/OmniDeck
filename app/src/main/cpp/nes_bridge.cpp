// SPDX-License-Identifier: GPL-3.0-or-later
// FCEUmm (GPL-2.0-o-posterior) en libfceumm_libretro.so.
#include "dyn_core.h"
struct Nes { static constexpr const char* lib = "libfceumm_libretro.so"; static constexpr const char* name = "local.nes";
    static constexpr unsigned W = 256, H = 240; static constexpr int minRom = 16, rate = 48000; };
DYN_JNI(NesCore, Nes)
