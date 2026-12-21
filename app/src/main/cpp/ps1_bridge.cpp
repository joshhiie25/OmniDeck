// SPDX-License-Identifier: GPL-3.0-or-later
// PCSX ReARMed (GPL-2.0-o-posterior) en libpcsx_rearmed_libretro.so. La "ROM" es la ruta de un .cue/.chd/.iso/.pbp preparada por Kotlin.
#include <cstring>
#include "dyn_core.h"
struct Ps1 { static constexpr const char* lib = "libpcsx_rearmed_libretro.so"; static constexpr const char* name = "local.ps1";
    static constexpr unsigned W = 640, H = 480; static constexpr int minRom = 1, rate = 44100;
    static constexpr bool path = true;
    // La tarjeta de memoria 1 la gestiona OmniDeck (se guarda con el resto de partidas); la 2 queda desactivada.
    static const char* option(const char* key) { return !strcmp(key, "pcsx_rearmed_memcard1") ? "libretro" : nullptr; }
    static constexpr size_t maxState = 8 * 1024 * 1024; };
DYN_JNI(Ps1Core, Ps1)
