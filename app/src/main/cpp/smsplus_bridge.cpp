// SPDX-License-Identifier: GPL-3.0-or-later
#include "dyn_core.h"

struct MasterSystem {
    static constexpr const char* lib = "libsmsplus_libretro.so";
    static constexpr const char* name = "local.sms";
    static constexpr unsigned W = 256, H = 192;
    static constexpr int minRom = 8192, rate = 44100;
};

struct GameGear : MasterSystem {
    static constexpr const char* name = "local.gg";
    static constexpr unsigned W = 160, H = 144;
};

DYN_JNI(SmsCore, MasterSystem)
DYN_JNI(GgCore, GameGear)
