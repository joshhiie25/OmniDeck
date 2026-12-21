// SPDX-License-Identifier: GPL-3.0-or-later
// A single GameThread owns this Libretro instance, including state I/O.
#include <jni.h>
#include <android/bitmap.h>
#include <algorithm>
#include <cstring>
#include <vector>
#include "libretro.h"

namespace {
bool loaded = false;
int buttons;
uint16_t screen[144][160]{};
int16_t audio[4096];
size_t samples;
const char* palette = "Original";

bool environment(unsigned command, void *data) {
    switch (command) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            return *static_cast<retro_pixel_format*>(data) == RETRO_PIXEL_FORMAT_RGB565;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            auto *v = static_cast<retro_variable*>(data);
            if (!strcmp(v->key, "gearboy_sgb")) v->value = "Disabled";
            else if (!strcmp(v->key, "gearboy_palette")) v->value = palette;
            else return false;
            return true;
        }
        default: return false;
    }
}
void video(const void *buf, unsigned w, unsigned h, size_t pitch) {
    if (!buf || w != 160 || h != 144 || pitch < 320) return;
    for (unsigned y = 0; y < 144; ++y)
        memcpy(screen[y], static_cast<const char*>(buf) + pitch * y, 320);
}
size_t batch(const int16_t *p, size_t frames) {
    const auto n = std::min(frames * 2, 4096 - samples);
    memcpy(audio + samples, p, n * sizeof(int16_t));
    samples += n;
    return frames;
}
int16_t input(unsigned port, unsigned device, unsigned, unsigned id) {
    if (port || device != RETRO_DEVICE_JOYPAD) return 0;
    if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return buttons;
    return id < 16 ? ((buttons >> id) & 1) : 0;
}
size_t bytes(int type) {
    if (!loaded) return 0;
    if (type == 2) return retro_serialize_size();
    if (type != 0 && type != 1) return 0;
    return retro_get_memory_data(type) ? retro_get_memory_size(type) : 0;
}
}

#define JNI(name) extern "C" JNIEXPORT
#define METHOD(name) JNICALL Java_org_omnideck_app_Core_##name

JNI(open) jboolean METHOD(open)(JNIEnv *env, jobject, jbyteArray rom, jint colors) {
    auto n = env->GetArrayLength(rom);
    if (loaded || n < 32768 || n > 8388608 || n % 16384 != 0) return false;
    std::vector<jbyte> data(n);
    env->GetByteArrayRegion(rom, 0, n, data.data());
    palette = colors == 1 ? "B/W" : colors == 2 ? "Autumn" : "Original";
    retro_set_environment(environment);
    retro_set_video_refresh(video);
    retro_set_input_poll([](){});
    retro_set_input_state(input);
    retro_set_audio_sample_batch(batch);
    retro_set_audio_sample([](int16_t l,int16_t r){ int16_t lr[] = {l,r}; batch(lr,1); });
    retro_init();
    retro_game_info info { "local.gb", data.data(), data.size(), nullptr };
    loaded = retro_load_game(&info);
    if (!loaded) retro_deinit();
    else retro_set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    return loaded;
}

JNI(step) jint METHOD(step)(JNIEnv *env, jobject, jobject bitmap, jshortArray out, jint mask) {
    if (!loaded) return 0;
    buttons = mask;
    samples = 0;
    retro_run();
    AndroidBitmapInfo info{};
    void* dst = nullptr;
    if (!AndroidBitmap_getInfo(env, bitmap, &info) && info.width == 160 && info.height == 144 &&
        info.format == ANDROID_BITMAP_FORMAT_RGB_565 && !AndroidBitmap_lockPixels(env, bitmap, &dst)) {
        for (unsigned y = 0; y < 144; ++y)
            memcpy(static_cast<char*>(dst) + y * info.stride, screen[y], 320);
        AndroidBitmap_unlockPixels(env, bitmap);
    }
    auto n = std::min(samples, size_t(env->GetArrayLength(out)));
    env->SetShortArrayRegion(out, 0, n, audio);
    return static_cast<jint>(n);
}

// 0 = battery RAM, 1 = real-time clock, 2 = complete quick state.
JNI(snapshot) jbyteArray METHOD(snapshot)(JNIEnv *env, jobject, jint type) {
    auto n = bytes(type);
    if (!n || n > 4 * 1024 * 1024) return nullptr;
    std::vector<jbyte> data(n);
    if (type == 2) {
        if (!retro_serialize(data.data(), n)) return nullptr;
    } else memcpy(data.data(), retro_get_memory_data(type), n);
    auto result = env->NewByteArray(n);
    if (result) env->SetByteArrayRegion(result, 0, n, data.data());
    return result;
}
JNI(restore) jboolean METHOD(restore)(JNIEnv *env, jobject, jint type, jbyteArray array) {
    auto n = bytes(type);
    if (!n || n != size_t(env->GetArrayLength(array)) || n > 4 * 1024 * 1024) return false;
    std::vector<jbyte> data(n);
    env->GetByteArrayRegion(array, 0, n, data.data());
    if (type == 2) return retro_unserialize(data.data(), n);
    memcpy(retro_get_memory_data(type), data.data(), n);
    return true;
}
JNI(reset) void METHOD(reset)(JNIEnv*, jobject) { if (loaded) retro_reset(); }
JNI(close) void METHOD(close)(JNIEnv*, jobject) {
    if (loaded) retro_deinit();
    loaded = false;
}
