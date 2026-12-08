#include <jni.h>
#include <android/asset_manager_jni.h>
#include <android/log.h>

#include "AudioEngine.h"
#include "LibretroCore.h"
#include "GbaRenderer.h"

#include <atomic>
#include <cstdio>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "GbaJni"
#define ALOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {
std::unique_ptr<AudioEngine> g_audio;
std::unique_ptr<LibretroCore> g_core;
std::unique_ptr<GbaRenderer> g_renderer;

std::atomic<int> g_fastForward{1};
std::atomic<bool> g_paused{false};
std::vector<uint8_t> g_scratchRgba;
Hd2dLayerFrame g_scratchLayers;
}

extern "C" {

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeInit(
    JNIEnv* env,
    jobject /*thiz*/,
    jobject assetManager,
    jstring systemDir,
    jstring saveDir
) {
    if (!g_audio) g_audio = std::make_unique<AudioEngine>();
    if (!g_core) {
        g_core = std::make_unique<LibretroCore>();
        g_core->setAudioEngine(g_audio.get());
    }
    if (!g_renderer) g_renderer = std::make_unique<GbaRenderer>();

    AAssetManager* mgr = AAssetManager_fromJava(env, assetManager);
    g_renderer->setAssetManager(mgr);

    const char* sysStr = env->GetStringUTFChars(systemDir, nullptr);
    const char* saveStr = env->GetStringUTFChars(saveDir, nullptr);
    g_core->setDirectories(sysStr ? sysStr : "", saveStr ? saveStr : "");
    if (sysStr) env->ReleaseStringUTFChars(systemDir, sysStr);
    if (saveStr) env->ReleaseStringUTFChars(saveDir, saveStr);

    ALOGI("NativeEngine initialized");
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeLoadCore(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring coreSoPath
) {
    if (!g_core) return JNI_FALSE;
    const char* path = env->GetStringUTFChars(coreSoPath, nullptr);
    bool ok = path ? g_core->loadCore(path) : false;
    if (path) env->ReleaseStringUTFChars(coreSoPath, path);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeLoadRom(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring romPath,
    jstring srmPath,
    jboolean skipBios
) {
    if (!g_core) return JNI_FALSE;
    const char* rPath = env->GetStringUTFChars(romPath, nullptr);
    const char* sPath = env->GetStringUTFChars(srmPath, nullptr);
    bool ok = (rPath && sPath) ? g_core->loadGame(rPath, sPath, skipBios == JNI_TRUE) : false;
    if (rPath) env->ReleaseStringUTFChars(romPath, rPath);
    if (sPath) env->ReleaseStringUTFChars(srmPath, sPath);
    if (ok && g_audio) {
        g_audio->setPaused(false);
        g_audio->setMuted(g_fastForward.load() > 1);
    }
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeUnloadRom(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (g_audio) g_audio->stop();
    if (g_core) g_core->unloadGame();
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeResetGame(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (g_core) g_core->resetGame();
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetInputMask(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint mask
) {
    if (g_core) g_core->setInputMask(static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetPaused(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jboolean paused
) {
    bool p = (paused == JNI_TRUE);
    g_paused.store(p);
    if (g_audio) g_audio->setPaused(p);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetFastForward(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint multiplier
) {
    int ff = std::max(1, std::min(8, static_cast<int>(multiplier)));
    g_fastForward.store(ff);
    if (g_audio) g_audio->setMuted(ff > 1);
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeStepFrame(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (!g_core || g_paused.load() || !g_core->isGameLoaded()) return JNI_FALSE;
    int steps = g_fastForward.load();
    bool produced = false;
    for (int i = 0; i < steps; ++i) {
        produced |= g_core->runFrame(steps == 1);
    }
    return produced ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSaveState(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring statePath
) {
    if (!g_core) return JNI_FALSE;
    const char* p = env->GetStringUTFChars(statePath, nullptr);
    bool ok = p ? g_core->saveStateToFile(p) : false;
    if (p) env->ReleaseStringUTFChars(statePath, p);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeLoadState(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring statePath
) {
    if (!g_core) return JNI_FALSE;
    const char* p = env->GetStringUTFChars(statePath, nullptr);
    bool ok = p ? g_core->loadStateFromFile(p) : false;
    if (p) env->ReleaseStringUTFChars(statePath, p);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeCaptureFrameRgba(JNIEnv* env, jobject /*thiz*/) {
    if (!g_core) return nullptr;
    std::vector<uint8_t> buf;
    uint32_t w = 0, h = 0;
    uint64_t fid = 0;
    float amb[12];
    if (!g_core->copyLatestFrame(buf, w, h, fid, amb) || buf.empty()) {
        return nullptr;
    }
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(buf.size()));
    if (arr) {
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(buf.size()), reinterpret_cast<const jbyte*>(buf.data()));
    }
    return arr;
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativePushRewindSnapshot(JNIEnv* /*env*/, jobject /*thiz*/) {
    return (g_core && g_core->pushRewindSnapshot()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeStepRewind(JNIEnv* /*env*/, jobject /*thiz*/) {
    return (g_core && g_core->stepRewind()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeClearRewind(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (g_core) g_core->clearRewind();
}

JNIEXPORT jint JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeGetRewindCount(JNIEnv* /*env*/, jobject /*thiz*/) {
    return g_core ? g_core->getRewindCount() : 0;
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetRewindCapacity(JNIEnv* /*env*/, jobject /*thiz*/, jint maxSnapshots) {
    if (g_core) g_core->setMaxRewindSnapshots(maxSnapshots);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeApplyCheats(
    JNIEnv* env,
    jobject /*thiz*/,
    jobjectArray codes
) {
    if (!g_core) return;
    std::vector<std::string> vec;
    if (codes) {
        jsize n = env->GetArrayLength(codes);
        vec.reserve(static_cast<size_t>(n));
        for (jsize i = 0; i < n; ++i) {
            auto jstr = static_cast<jstring>(env->GetObjectArrayElement(codes, i));
            if (jstr) {
                const char* cs = env->GetStringUTFChars(jstr, nullptr);
                if (cs) {
                    vec.emplace_back(cs);
                    env->ReleaseStringUTFChars(jstr, cs);
                }
                env->DeleteLocalRef(jstr);
            }
        }
    }
    g_core->applyCheats(vec);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSaveSrm(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (g_core) g_core->saveSrm();
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeOnSurfaceCreated(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (g_renderer) g_renderer->onSurfaceCreated();
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeOnSurfaceChanged(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint width,
    jint height
) {
    if (g_renderer) g_renderer->onSurfaceChanged(width, height);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeOnSurfaceDestroyed(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (g_renderer) g_renderer->onSurfaceDestroyed();
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeRenderFrame(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint viewX,
    jint viewY,
    jint viewW,
    jint viewH,
    jint surfaceW,
    jint surfaceH
) {
    if (!g_renderer) return;
    uint32_t w = 240, h = 160;
    uint64_t fid = 0;
    float amb[12] = {};
    const uint8_t* ptr = nullptr;
    if (g_core && g_core->copyLatestFrame(g_scratchRgba, w, h, fid, amb)) {
        ptr = g_scratchRgba.data();
    }
    const Hd2dLayerFrame* layersPtr = nullptr;
    uint64_t layersFid = 0;
    if (g_core && g_core->copyLatestHd2dLayers(g_scratchLayers, layersFid)) {
        layersPtr = &g_scratchLayers;
    }
    g_renderer->renderFrame(ptr, w, h, fid, amb, layersPtr, layersFid, viewX, viewY, viewW, viewH, surfaceW, surfaceH);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetShaderConfig(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint shaderId,
    jint colorCorrection,
    jfloat interframeBlend
) {
    if (g_renderer) g_renderer->setShaderConfig(shaderId, colorCorrection, interframeBlend);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetBezelStyle(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint bezelStyle
) {
    if (g_renderer) g_renderer->setBezelStyle(bezelStyle);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetCustomBezelRgba(
    JNIEnv* env,
    jobject /*thiz*/,
    jbyteArray rgba,
    jint width,
    jint height
) {
    if (!g_renderer) return;
    if (!rgba) {
        g_renderer->setCustomBezelRgba(nullptr, 0, 0);
        return;
    }
    jsize len = env->GetArrayLength(rgba);
    std::vector<uint8_t> buf(static_cast<size_t>(len));
    env->GetByteArrayRegion(rgba, 0, len, reinterpret_cast<jbyte*>(buf.data()));
    g_renderer->setCustomBezelRgba(buf.data(), width, height);
}

JNIEXPORT jdouble JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeGetTargetFps(JNIEnv* /*env*/, jobject /*thiz*/) {
    return g_core ? g_core->getTargetFps() : 59.7275;
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetKeepSramOnLoadState(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jboolean keep
) {
    if (g_core) g_core->setKeepSaveDataOnLoadState(keep == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetRunAheadFrames(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint frames
) {
    if (g_core) g_core->setRunAheadFrames(static_cast<int>(frames));
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetRtcOffsetHours(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint offsetHours,
    jint baseTzOffsetMinutes
) {
    if (g_core) g_core->setRtcOffsetHours(static_cast<int>(offsetHours), static_cast<int>(baseTzOffsetMinutes));
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetSolarSensorLevel(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jint level
) {
    if (g_core) g_core->setSolarSensorLevel(static_cast<int>(level));
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeUpdateSensors(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jfloat ax,
    jfloat ay,
    jfloat az,
    jfloat gx,
    jfloat gy,
    jfloat gz,
    jfloat illuminance
) {
    if (g_core) g_core->setSensorValues(ax, ay, az, gx, gy, gz, illuminance);
}

JNIEXPORT jint JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeConsumeRumbleState(JNIEnv* /*env*/, jobject /*thiz*/) {
    return g_core ? static_cast<jint>(g_core->consumeRumblePacked()) : -1;
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetAdaptiveHapticsConfig(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jboolean enabled,
    jfloat intensity,
    jboolean suppressForNativeCart
) {
    if (g_core) {
        g_core->setAdaptiveHapticsConfig(
            enabled == JNI_TRUE,
            static_cast<float>(intensity),
            suppressForNativeCart == JNI_TRUE
        );
    }
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetHd2dConfig(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jboolean enabled,
    jfloat parallax,
    jfloat blur,
    jfloat bloom,
    jfloat lighting,
    jfloat dioramaTilt,
    jfloat dynamicLights,
    jfloat waterFx
) {
    bool isEnabled = (enabled == JNI_TRUE);
    if (g_core) {
        g_core->setHd2dEnabled(isEnabled);
    }
    if (g_renderer) {
        Hd2dRenderConfig cfg;
        cfg.enabled = isEnabled;
        cfg.parallaxStrength = parallax;
        cfg.blurStrength = blur;
        cfg.bloomStrength = bloom;
        cfg.lightStrength = lighting;
        cfg.dioramaTilt = dioramaTilt;
        cfg.dynamicLightStrength = dynamicLights;
        cfg.waterFxStrength = waterFx;
        g_renderer->setHd2dConfig(cfg);
    }
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeSetHd2dCamera(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jfloat yaw,
    jfloat pitch
) {
    if (g_renderer) g_renderer->setHd2dCamera(yaw, pitch);
}

JNIEXPORT jboolean JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeIsHd2dMultiLayerActive(JNIEnv* /*env*/, jobject /*thiz*/) {
    return (g_core && g_core->isHd2dMultiLayerActive()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeGetHd2dDebugSummary(JNIEnv* env, jobject /*thiz*/) {
    if (!g_renderer || !g_renderer->isHd2dPipelineReady()) {
        return env->NewStringUTF("Shader 未就绪（请确认 OpenGL ES 3.0 已加载）");
    }
    if (!g_core || !g_core->isGameLoaded()) {
        return env->NewStringUTF("等待游戏启动中...");
    }
    const Hd2dDiagnostics diag = g_core->getHd2dDiagnostics();
    char buf[224];
    if (!diag.ppuValid) {
        std::snprintf(buf, sizeof(buf), "单层沙盘景深（当前核心未暴露 PPU 内存，建议切换 mGBA）");
    } else if (diag.multiLayerActive) {
        std::snprintf(
            buf, sizeof(buf),
            "真多卷轴 %d 层透视（Mode %d · BG%d/OAM%d · 匹配%.0f%% · 光源%d%s）",
            diag.planeCount, diag.bgMode, diag.activeBgCount, diag.activeOamBuckets,
            diag.matchRatio * 100.0f, diag.activeLightCount,
            diag.waterDetected ? " · 水面✓" : ""
        );
    } else {
        std::snprintf(
            buf, sizeof(buf),
            "单层沙盘景深（Mode %d · BG%d/OAM%d · 匹配%.0f%%）",
            diag.bgMode, diag.activeBgCount, diag.activeOamBuckets,
            diag.matchRatio * 100.0f
        );
    }
    return env->NewStringUTF(buf);
}

JNIEXPORT void JNICALL
Java_com_gbastudio_app_engine_NativeEngine_nativeRelease(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (g_audio) g_audio->stop();
    if (g_core) g_core->unloadCore();
}

} // extern "C"
