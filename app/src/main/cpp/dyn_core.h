// SPDX-License-Identifier: GPL-3.0-or-later
// Puente genérico para núcleos Libretro en bibliotecas aparte (dlopen). Cada núcleo es una instancia de plantilla
// con su propio estado. Un único GameThread es dueño de cada instancia, igual que en bridge.cpp.
#pragma once
#include <jni.h>
#include <android/bitmap.h>
#include <dlfcn.h>
#include <android/log.h>
#include <cstdarg>
#include <algorithm>
#include <cstring>
#include <string>
#include <vector>
#include <type_traits>
#include "libretro.h"

inline std::string systemDir;
// Rasgos opcionales de cada núcleo: T::path (la "ROM" es la ruta de un archivo) y T::maxState (tamaño máximo de un guardado rápido).
template <class U, class = void> struct IsPath : std::false_type {};
template <class U> struct IsPath<U, std::void_t<decltype(U::path)>> : std::bool_constant<U::path> {};
// Opciones fijas del núcleo (U::option(clave) devuelve el valor o nullptr).
template <class U, class = void> struct HasOptions : std::false_type {};
template <class U> struct HasOptions<U, std::void_t<decltype(U::option("")), decltype(U::path)>> : std::true_type {};
template <class U, class = void> struct StateCap { static constexpr size_t v = 4 * 1024 * 1024; };
template <class U> struct StateCap<U, std::void_t<decltype(U::maxState)>> { static constexpr size_t v = U::maxState; };
template <class T> struct DynCore {
    struct Api {
        void (*set_environment)(retro_environment_t);
        void (*set_video_refresh)(retro_video_refresh_t);
        void (*set_audio_sample)(retro_audio_sample_t);
        void (*set_audio_sample_batch)(retro_audio_sample_batch_t);
        void (*set_input_poll)(retro_input_poll_t);
        void (*set_input_state)(retro_input_state_t);
        void (*init)();
        void (*deinit)();
        bool (*load_game)(const retro_game_info*);
        void (*unload_game)();
        void (*run)();
        void (*reset)();
        size_t (*serialize_size)();
        bool (*serialize)(void*, size_t);
        bool (*unserialize)(const void*, size_t);
        void* (*get_memory_data)(unsigned);
        size_t (*get_memory_size)(unsigned);
        void (*get_system_av_info)(retro_system_av_info*);
    };
    static inline Api api{};
    static inline void* handle = nullptr;
    static inline bool loaded = false;
    static inline int buttons = 0;
    static inline int others[3] = {0, 0, 0}; // jugadores 2 a 4
    static inline retro_pixel_format format = RETRO_PIXEL_FORMAT_RGB565;
    static inline std::vector<uint16_t> screen;
    static inline int16_t audio[16384];
    static inline size_t samples = 0;
    static inline int rateHz = T::rate;
    static inline double fps = 60.0;
    static inline retro_game_info_ext ext{};

    template <class F> static bool bind(F& slot, const char* name) {
        slot = reinterpret_cast<F>(dlsym(handle, name));
        return slot != nullptr;
    }
    static bool open_library() {
        if (handle) return true;
        handle = dlopen(T::lib, RTLD_NOW | RTLD_LOCAL);
        if (!handle) { __android_log_print(ANDROID_LOG_ERROR, "OmniDeck", "dlopen %s: %s", T::lib, dlerror()); return false; }
        bool ok = bind(api.set_environment, "retro_set_environment") && bind(api.set_video_refresh, "retro_set_video_refresh") &&
            bind(api.set_audio_sample, "retro_set_audio_sample") && bind(api.set_audio_sample_batch, "retro_set_audio_sample_batch") &&
            bind(api.set_input_poll, "retro_set_input_poll") && bind(api.set_input_state, "retro_set_input_state") &&
            bind(api.init, "retro_init") && bind(api.deinit, "retro_deinit") && bind(api.load_game, "retro_load_game") &&
            bind(api.unload_game, "retro_unload_game") && bind(api.run, "retro_run") && bind(api.reset, "retro_reset") &&
            bind(api.serialize_size, "retro_serialize_size") && bind(api.serialize, "retro_serialize") &&
            bind(api.unserialize, "retro_unserialize") && bind(api.get_memory_data, "retro_get_memory_data") &&
            bind(api.get_memory_size, "retro_get_memory_size") && bind(api.get_system_av_info, "retro_get_system_av_info");
        if (!ok) { __android_log_print(ANDROID_LOG_ERROR, "OmniDeck", "%s: faltan funciones retro_*", T::lib); dlclose(handle); handle = nullptr; }
        return ok;
    }
    static void logcb(enum retro_log_level level, const char *fmt, ...) {
        va_list args;
        va_start(args, fmt);
        __android_log_vprint(level >= RETRO_LOG_ERROR ? ANDROID_LOG_ERROR : level == RETRO_LOG_WARN ? ANDROID_LOG_WARN : ANDROID_LOG_DEBUG, T::name, fmt, args);
        va_end(args);
    }
    static bool environment(unsigned command, void *data) {
        switch (command) {
            case RETRO_ENVIRONMENT_GET_GAME_INFO_EXT:
                // Algunos núcleos (FCEUmm) solo aceptan la ROM en memoria por este entorno.
                if (!ext.data) return false;
                *static_cast<const retro_game_info_ext**>(data) = &ext;
                return true;
            case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
                // Carpeta privada con las BIOS que el usuario importó (vacía = sin BIOS).
                if (systemDir.empty()) return false;
                *static_cast<const char**>(data) = systemDir.c_str();
                return true;
            case RETRO_ENVIRONMENT_GET_VARIABLE:
                if constexpr (HasOptions<T>::value) {
                    auto var = static_cast<retro_variable*>(data);
                    if (auto v = T::option(var->key)) { var->value = v; return true; }
                }
                return false;
            case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
                static_cast<retro_log_callback*>(data)->log = logcb;
                return true;
            case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
                auto f = *static_cast<retro_pixel_format*>(data);
                if (f != RETRO_PIXEL_FORMAT_RGB565 && f != RETRO_PIXEL_FORMAT_XRGB8888) return false;
                format = f;
                return true;
            }
            case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO: {
                // Algunos núcleos (GBA) cambian la frecuencia de audio mientras corren.
                auto rate = static_cast<retro_system_av_info*>(data)->timing.sample_rate;
                if (rate >= 8000 && rate <= 96000) rateHz = static_cast<int>(rate);
                return true;
            }
            case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            case RETRO_ENVIRONMENT_GET_CAN_DUPE:
                return true;
            default: return false;
        }
    }
    static void video(const void *buf, unsigned w, unsigned h, size_t pitch) {
        // Algunos núcleos (SNES) cambian de tamaño entre fotogramas: se escala por vecino más cercano al tamaño fijo.
        if (!buf || w == 0 || h == 0 || w > 4096 || h > 4096) return;
        const bool wide = format == RETRO_PIXEL_FORMAT_XRGB8888;
        if (pitch < w * (wide ? 4 : 2)) return;
        for (unsigned y = 0; y < T::H; ++y) {
            auto row = static_cast<const char*>(buf) + pitch * (y * h / T::H);
            auto out = screen.data() + y * T::W;
            if (!wide && w == T::W) { memcpy(out, row, T::W * 2); continue; }
            for (unsigned x = 0; x < T::W; ++x) {
                unsigned sx = x * w / T::W;
                if (!wide) { out[x] = reinterpret_cast<const uint16_t*>(row)[sx]; continue; }
                uint32_t c = reinterpret_cast<const uint32_t*>(row)[sx];
                out[x] = static_cast<uint16_t>(((c >> 8) & 0xF800) | ((c >> 5) & 0x07E0) | ((c >> 3) & 0x001F));
            }
        }
    }
    static size_t batch(const int16_t *p, size_t frames) {
        const auto n = std::min(frames * 2, sizeof(audio) / sizeof(audio[0]) - samples);
        memcpy(audio + samples, p, n * sizeof(int16_t));
        samples += n;
        return frames;
    }
    static int16_t input(unsigned port, unsigned device, unsigned, unsigned id) {
        if (port > 3 || device != RETRO_DEVICE_JOYPAD) return 0;
        const int b = port ? others[port - 1] : buttons;
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return b;
        return id < 16 ? ((b >> id) & 1) : 0;
    }
    static size_t bytes(int type) {
        if (!loaded) return 0;
        if (type == 2) return api.serialize_size();
        if (type != 0 && type != 1) return 0;
        return api.get_memory_data(type) ? api.get_memory_size(type) : 0;
    }

    static jboolean open(JNIEnv *env, jbyteArray rom) {
        auto n = env->GetArrayLength(rom);
        if (loaded || n < T::minRom || n > 33554432 || !open_library()) return false;
        std::vector<jbyte> data(n);
        env->GetByteArrayRegion(rom, 0, n, data.data());
        constexpr bool byPath = IsPath<T>::value;
        const std::string romPath(data.begin(), data.end());
        screen.assign(T::W * T::H, 0);
        api.set_environment(environment);
        api.set_video_refresh(video);
        api.set_input_poll([](){});
        api.set_input_state(input);
        api.set_audio_sample_batch(batch);
        api.set_audio_sample([](int16_t l, int16_t r){ int16_t lr[] = {l, r}; batch(lr, 1); });
        api.init();
        retro_game_info info { byPath ? romPath.c_str() : T::name, byPath ? nullptr : data.data(), byPath ? 0 : data.size(), nullptr };
        ext = {};
        if (!byPath) {
            ext.full_path = T::name;
            ext.name = "local";
            ext.ext = T::name + 6;
            ext.dir = "";
            ext.data = data.data();
            ext.size = data.size();
            ext.persistent_data = true;
        }
        loaded = api.load_game(&info);
        ext = {};
        if (!loaded) { __android_log_print(ANDROID_LOG_ERROR, "OmniDeck", "%s rechazó la ROM (%d bytes)", T::lib, int(n)); api.deinit(); return false; }
        retro_system_av_info av{};
        api.get_system_av_info(&av);
        if (av.timing.sample_rate >= 8000 && av.timing.sample_rate <= 96000) rateHz = static_cast<int>(av.timing.sample_rate);
        if (av.timing.fps >= 24 && av.timing.fps <= 120) fps = av.timing.fps;
        return true;
    }
    static jint step(JNIEnv *env, jobject bitmap, jshortArray out, jint mask) {
        if (!loaded) return 0;
        buttons = mask;
        samples = 0;
        api.run();
        AndroidBitmapInfo info{};
        void* dst = nullptr;
        if (!AndroidBitmap_getInfo(env, bitmap, &info) && info.width == T::W && info.height == T::H &&
            info.format == ANDROID_BITMAP_FORMAT_RGB_565 && !AndroidBitmap_lockPixels(env, bitmap, &dst)) {
            for (unsigned y = 0; y < T::H; ++y)
                memcpy(static_cast<char*>(dst) + y * info.stride, screen.data() + y * T::W, T::W * 2);
            AndroidBitmap_unlockPixels(env, bitmap);
        }
        auto n = std::min(samples, size_t(env->GetArrayLength(out)));
        env->SetShortArrayRegion(out, 0, n, audio);
        return static_cast<jint>(n);
    }
    static jbyteArray snapshot(JNIEnv *env, jint type) {
        auto n = bytes(type);
        if (!n || n > StateCap<T>::v) return nullptr;
        std::vector<jbyte> data(n);
        if (type == 2) {
            if (!api.serialize(data.data(), n)) return nullptr;
        } else memcpy(data.data(), api.get_memory_data(type), n);
        auto result = env->NewByteArray(n);
        if (result) env->SetByteArrayRegion(result, 0, n, data.data());
        return result;
    }
    static jboolean restore(JNIEnv *env, jint type, jbyteArray array) {
        auto n = bytes(type);
        // La memoria de guardado puede tener un tamaño distinto al detectado: se admite un archivo no mayor que el búfer.
        auto given = size_t(env->GetArrayLength(array));
        if (!n || n > StateCap<T>::v || (type == 2 ? given != n : given > n)) return false;
        std::vector<jbyte> data(given);
        env->GetByteArrayRegion(array, 0, given, data.data());
        if (type == 2) return api.unserialize(data.data(), given);
        memcpy(api.get_memory_data(type), data.data(), given);
        return true;
    }
    static void pads(jint a, jint b, jint c) { others[0] = a; others[1] = b; others[2] = c; }
    static void reset() { if (loaded) api.reset(); }
    static void close() {
        if (loaded) { api.unload_game(); api.deinit(); }
        loaded = false;
    }
};

#define DYN_JNI(Class, T) \
    using B##Class = DynCore<T>; \
    extern "C" JNIEXPORT jboolean JNICALL Java_org_omnideck_app_##Class##_open(JNIEnv *e, jobject, jbyteArray r, jint) { return B##Class::open(e, r); } \
    extern "C" JNIEXPORT jint JNICALL Java_org_omnideck_app_##Class##_rate(JNIEnv*, jobject) { return B##Class::rateHz; } \
    extern "C" JNIEXPORT jint JNICALL Java_org_omnideck_app_##Class##_step(JNIEnv *e, jobject, jobject b, jshortArray o, jint m) { return B##Class::step(e, b, o, m); } \
    extern "C" JNIEXPORT jbyteArray JNICALL Java_org_omnideck_app_##Class##_snapshot(JNIEnv *e, jobject, jint t) { return B##Class::snapshot(e, t); } \
    extern "C" JNIEXPORT jboolean JNICALL Java_org_omnideck_app_##Class##_restore(JNIEnv *e, jobject, jint t, jbyteArray a) { return B##Class::restore(e, t, a); } \
    extern "C" JNIEXPORT void JNICALL Java_org_omnideck_app_##Class##_pads(JNIEnv*, jobject, jint a, jint b, jint c) { B##Class::pads(a, b, c); } \
    extern "C" JNIEXPORT void JNICALL Java_org_omnideck_app_##Class##_reset(JNIEnv*, jobject) { B##Class::reset(); } \
    extern "C" JNIEXPORT jlong JNICALL Java_org_omnideck_app_##Class##_period(JNIEnv*, jobject) { return static_cast<jlong>(1e9 / B##Class::fps); } \
    extern "C" JNIEXPORT void JNICALL Java_org_omnideck_app_##Class##_close(JNIEnv*, jobject) { B##Class::close(); }
