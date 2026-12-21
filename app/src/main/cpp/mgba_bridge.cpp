// SPDX-License-Identifier: GPL-3.0-or-later
// mGBA (MPL-2.0) en libmgba_libretro.so.
#include "dyn_core.h"
struct Gba { static constexpr const char* lib = "libmgba_libretro.so"; static constexpr const char* name = "local.gba";
    static constexpr unsigned W = 240, H = 160; static constexpr int minRom = 192, rate = 32768; };
DYN_JNI(GbaCore, Gba)

// Directorio con las BIOS importadas por el usuario (solo mGBA lo usa hoy: gba_bios.bin).
extern "C" JNIEXPORT void JNICALL Java_org_omnideck_app_BiosNative_setDir(JNIEnv* env, jobject, jstring path) {
    const char* chars = env->GetStringUTFChars(path, nullptr);
    systemDir = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(path, chars);
}
