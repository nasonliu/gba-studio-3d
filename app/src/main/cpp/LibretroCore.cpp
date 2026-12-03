#include "LibretroCore.h"

#include <android/log.h>
#include <dlfcn.h>
#include <zlib.h>

#include <algorithm>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <fstream>

#define LOG_TAG "GbaLibretro"
#define ALOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define ALOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define ALOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static LibretroCore* g_instance = nullptr;

LibretroCore* LibretroCore::instance() {
    return g_instance;
}

LibretroCore::LibretroCore() : rgbaFrame_(240 * 160 * 4, 0) {
    g_instance = this;
    // Zero-config optimal defaults for GBA cores
    variables_["mgba_use_bios"] = "ON";
    variables_["mgba_skip_bios"] = "ON";
    variables_["mgba_color_correction"] = "OFF";
    variables_["mgba_interframe_blending"] = "OFF";
    variables_["mgba_idle_optimization"] = "Remove Known";
    variables_["mgba_frameskip"] = "disabled";
    variables_["mgba_audio_low_pass_filter"] = "enabled";
    variables_["mgba_audio_low_pass_range"] = "60";
    variables_["mgba_allow_opposing_directions"] = "no";
    variables_["mgba_sgb_borders"] = "OFF";
    variables_["mgba_solar_sensor_level"] = "0";

    variables_["gpsp_bios"] = "builtin";
    variables_["gpsp_boot_mode"] = "game";
    variables_["gpsp_frameskip"] = "disabled";
    variables_["gpsp_color_correction"] = "disabled";
    variables_["gpsp_drc"] = "enabled";

    variables_["vbam_usebios"] = "disabled";
    variables_["vbam_colorcorrection"] = "disabled";
    variables_["vbam_layer_1"] = "enabled";
    variables_["vbam_layer_2"] = "enabled";
    variables_["vbam_layer_3"] = "enabled";
    variables_["vbam_layer_4"] = "enabled";
    variables_["vbam_layer_5"] = "enabled";
    variables_["vbam_layer_6"] = "enabled";
    variables_["vbam_layer_7"] = "enabled";
    variables_["vbam_layer_8"] = "enabled";
}

LibretroCore::~LibretroCore() {
    unloadCore();
    if (g_instance == this) {
        g_instance = nullptr;
    }
}

void LibretroCore::setDirectories(const std::string& systemDir, const std::string& saveDir) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    systemDir_ = systemDir;
    saveDir_ = saveDir;
}

void LibretroCore::setAudioEngine(AudioEngine* audio) {
    audioEngine_ = audio;
}

void LibretroCore::setVariable(const std::string& key, const std::string& value) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    variables_[key] = value;
    varUpdated_ = true;
}

void LibretroCore::setKeepSaveDataOnLoadState(bool keep) {
    keepSaveDataOnLoadState_.store(keep);
}

void LibretroCore::setRunAheadFrames(int frames) {
    runAheadFrames_.store(std::clamp(frames, 0, 2));
}

void LibretroCore::setRtcOffsetHours(int offsetHours, int baseTzOffsetMinutes) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!origTzCaptured_) {
        origTzCaptured_ = true;
        const char* cur = std::getenv("TZ");
        if (cur) {
            origTzSet_ = true;
            origTzValue_ = cur;
        } else {
            origTzSet_ = false;
            origTzValue_.clear();
        }
    }

    int clampedOffset = std::clamp(offsetHours, -12, 12);
    if (clampedOffset == 0) {
        if (origTzSet_) {
            setenv("TZ", origTzValue_.c_str(), 1);
        } else {
            unsetenv("TZ");
        }
        tzset();
        return;
    }

    int totalMin = std::clamp(baseTzOffsetMinutes + clampedOffset * 60, -24 * 60, 24 * 60);
    // POSIX TZ sign is inverted relative to UTC offset (UTC+8 => UTC-08:00)
    char sign = (totalMin >= 0) ? '-' : '+';
    int absMin = std::abs(totalMin);
    char buf[32];
    std::snprintf(buf, sizeof(buf), "UTC%c%02d:%02d", sign, absMin / 60, absMin % 60);
    setenv("TZ", buf, 1);
    tzset();
    ALOGI("RTC TZ override set to %s (offsetHours=%d, baseMin=%d)", buf, clampedOffset, baseTzOffsetMinutes);
}

void LibretroCore::setSolarSensorLevel(int level) {
    int clamped = std::clamp(level, 0, 10);
    setVariable("mgba_solar_sensor_level", std::to_string(clamped));
}

template <typename T>
static bool loadSym(void* handle, const char* name, T& outFn) {
    outFn = reinterpret_cast<T>(dlsym(handle, name));
    if (!outFn) {
        ALOGE("Missing libretro symbol: %s", name);
        return false;
    }
    return true;
}

bool LibretroCore::loadCore(const std::string& soPath) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    unloadCore();

    ALOGI("Loading libretro core: %s", soPath.c_str());
    dlHandle_ = dlopen(soPath.c_str(), RTLD_LAZY);
    if (!dlHandle_) {
        ALOGE("dlopen failed for %s: %s", soPath.c_str(), dlerror());
        return false;
    }

    bool ok = true;
    ok &= loadSym(dlHandle_, "retro_init", fnInit_);
    ok &= loadSym(dlHandle_, "retro_deinit", fnDeinit_);
    ok &= loadSym(dlHandle_, "retro_api_version", fnApiVersion_);
    ok &= loadSym(dlHandle_, "retro_get_system_info", fnGetSystemInfo_);
    ok &= loadSym(dlHandle_, "retro_get_system_av_info", fnGetSystemAvInfo_);
    ok &= loadSym(dlHandle_, "retro_set_environment", fnSetEnvironment_);
    ok &= loadSym(dlHandle_, "retro_set_video_refresh", fnSetVideoRefresh_);
    ok &= loadSym(dlHandle_, "retro_set_audio_sample", fnSetAudioSample_);
    ok &= loadSym(dlHandle_, "retro_set_audio_sample_batch", fnSetAudioSampleBatch_);
    ok &= loadSym(dlHandle_, "retro_set_input_poll", fnSetInputPoll_);
    ok &= loadSym(dlHandle_, "retro_set_input_state", fnSetInputState_);
    ok &= loadSym(dlHandle_, "retro_set_controller_port_device", fnSetControllerPortDevice_);
    ok &= loadSym(dlHandle_, "retro_reset", fnReset_);
    ok &= loadSym(dlHandle_, "retro_run", fnRun_);
    ok &= loadSym(dlHandle_, "retro_serialize_size", fnSerializeSize_);
    ok &= loadSym(dlHandle_, "retro_serialize", fnSerialize_);
    ok &= loadSym(dlHandle_, "retro_unserialize", fnUnserialize_);
    ok &= loadSym(dlHandle_, "retro_cheat_reset", fnCheatReset_);
    ok &= loadSym(dlHandle_, "retro_cheat_set", fnCheatSet_);
    ok &= loadSym(dlHandle_, "retro_load_game", fnLoadGame_);
    ok &= loadSym(dlHandle_, "retro_unload_game", fnUnloadGame_);
    ok &= loadSym(dlHandle_, "retro_get_memory_data", fnGetMemoryData_);
    ok &= loadSym(dlHandle_, "retro_get_memory_size", fnGetMemorySize_);

    if (!ok) {
        dlclose(dlHandle_);
        dlHandle_ = nullptr;
        return false;
    }

    useInputBitmasks_ = false;
    pixelFormat_ = RETRO_PIXEL_FORMAT_RGB565;

    fnSetEnvironment_(envCallback);
    fnInit_();
    fnSetVideoRefresh_(videoCallback);
    fnSetAudioSample_(audioSampleCallback);
    fnSetAudioSampleBatch_(audioBatchCallback);
    fnSetInputPoll_(inputPollCallback);
    fnSetInputState_(inputStateCallback);

    struct retro_system_info sysInfo{};
    fnGetSystemInfo_(&sysInfo);
    ALOGI("Core initialized: %s %s (need_fullpath=%d)",
          sysInfo.library_name ? sysInfo.library_name : "unknown",
          sysInfo.library_version ? sysInfo.library_version : "",
          sysInfo.need_fullpath ? 1 : 0);

    coreLoaded_.store(true);
    return true;
}

void LibretroCore::unloadCore() {
    if (gameLoaded_.load()) {
        saveSrm();
        if (fnUnloadGame_) {
            fnUnloadGame_();
        }
        gameLoaded_.store(false);
    }
    rewindQueue_.clear();
    runAheadBuf_.clear();
    loadedRomBuffer_.clear();
    sramShadow_.clear();
    suppressVideo_ = false;
    suppressAudio_ = false;

    if (coreLoaded_.load() && fnDeinit_) {
        fnDeinit_();
    }
    coreLoaded_.store(false);

    if (dlHandle_) {
        dlclose(dlHandle_);
        dlHandle_ = nullptr;
    }
}

bool LibretroCore::loadGame(const std::string& romPath, const std::string& srmPath, bool skipBios) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!coreLoaded_.load()) return false;

    if (gameLoaded_.load()) {
        saveSrm();
        fnUnloadGame_();
        gameLoaded_.store(false);
    }
    rewindQueue_.clear();
    sramShadow_.clear();

    variables_["mgba_skip_bios"] = skipBios ? "ON" : "OFF";
    variables_["gpsp_boot_mode"] = skipBios ? "game" : "bios";
    varUpdated_ = true;

    currentRomPath_ = romPath;
    currentSrmPath_ = srmPath;

    struct retro_system_info sysInfo{};
    fnGetSystemInfo_(&sysInfo);

    struct retro_game_info gameInfo{};
    gameInfo.path = currentRomPath_.c_str();

    if (!sysInfo.need_fullpath) {
        std::ifstream ifs(romPath, std::ios::binary | std::ios::ate);
        if (!ifs) {
            ALOGE("Cannot open ROM file: %s", romPath.c_str());
            return false;
        }
        std::streamsize sz = ifs.tellg();
        ifs.seekg(0, std::ios::beg);
        loadedRomBuffer_.resize(static_cast<size_t>(sz));
        if (sz > 0 && !ifs.read(reinterpret_cast<char*>(loadedRomBuffer_.data()), sz)) {
            ALOGE("Failed reading ROM file: %s", romPath.c_str());
            return false;
        }
        gameInfo.data = loadedRomBuffer_.data();
        gameInfo.size = loadedRomBuffer_.size();
    }

    if (!fnLoadGame_(&gameInfo)) {
        ALOGE("retro_load_game failed for %s", romPath.c_str());
        loadedRomBuffer_.clear();
        return false;
    }

    // Free ROM buffer if core copied it internally; keep only if needed? Safe to clear after loadGame for mGBA/gpSP.
    if (!sysInfo.need_fullpath) {
        // Keep buffer intact? Actually mGBA copies ROM bytes; gpSP uses fullpath or copies. Keeping small footprint or freeing is fine, let's clear if >0? No, safer to keep? No, GBA ROMs are max 32MB, keeping 16-32MB or freeing? Standard libretro frontends may free data if core didn't mark persistent; mGBA/gpSP copy ROM into internal ROM allocation. Wait: gpSP has need_fullpath=false or true; actually keeping loadedRomBuffer_ costs at most 32MB and guarantees zero dangling pointers! Let's keep it!
    }

    if (fnSetControllerPortDevice_) {
        fnSetControllerPortDevice_(0, RETRO_DEVICE_JOYPAD);
    }

    struct retro_system_av_info avInfo{};
    fnGetSystemAvInfo_(&avInfo);
    targetFps_ = avInfo.timing.fps > 1.0 ? avInfo.timing.fps : 59.7275;
    sampleRate_ = avInfo.timing.sample_rate > 1000.0 ? avInfo.timing.sample_rate : 32768.0;

    ALOGI("Game loaded: %s (%.4f fps, %.1f Hz, base=%ux%u)",
          romPath.c_str(), targetFps_, sampleRate_,
          avInfo.geometry.base_width, avInfo.geometry.base_height);

    if (audioEngine_) {
        audioEngine_->start(static_cast<int32_t>(sampleRate_));
    }

    gameLoaded_.store(true);
    loadSrm();
    return true;
}

void LibretroCore::unloadGame() {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (gameLoaded_.load()) {
        saveSrm();
        if (fnUnloadGame_) fnUnloadGame_();
        gameLoaded_.store(false);
    }
    rewindQueue_.clear();
    loadedRomBuffer_.clear();
}

void LibretroCore::resetGame() {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (gameLoaded_.load() && fnReset_) {
        fnReset_();
    }
}

bool LibretroCore::runFrame(bool allowRunAhead) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!gameLoaded_.load() || !fnRun_) return false;

    uint64_t before = frameCounter_;

    struct SuppressGuard {
        bool& v;
        bool& a;
        ~SuppressGuard() {
            v = false;
            a = false;
        }
    } guard{suppressVideo_, suppressAudio_};

    const int ahead = allowRunAhead ? runAheadFrames_.load() : 0;
    if (ahead > 0 && fnSerializeSize_ && fnSerialize_ && fnUnserialize_) {
        const size_t sz = fnSerializeSize_();
        if (sz > 0) {
            // Frame 0: advance core and emit real audio while suppressing speculative frame 0 video
            suppressVideo_ = true;
            suppressAudio_ = false;
            fnRun_();

            runAheadBuf_.resize(sz);
            if (fnSerialize_(runAheadBuf_.data(), sz)) {
                suppressAudio_ = true;
                for (int i = 0; i < ahead; ++i) {
                    suppressVideo_ = (i < ahead - 1);
                    fnRun_();
                }
                fnUnserialize_(runAheadBuf_.data(), sz);
            } else {
                suppressVideo_ = false;
                suppressAudio_ = true;
                fnRun_();
            }
        } else {
            fnRun_();
        }
    } else {
        fnRun_();
    }

    // Periodically flush SRAM if dirty (every ~120 frames = 2s)
    framesSinceSrmFlush_++;
    if (framesSinceSrmFlush_ >= 120) {
        framesSinceSrmFlush_ = 0;
        if (fnGetMemoryData_ && fnGetMemorySize_ && !currentSrmPath_.empty()) {
            size_t sz = fnGetMemorySize_(RETRO_MEMORY_SAVE_RAM);
            void* ptr = fnGetMemoryData_(RETRO_MEMORY_SAVE_RAM);
            if (ptr && sz > 0) {
                if (sramShadow_.size() != sz || std::memcmp(sramShadow_.data(), ptr, sz) != 0) {
                    sramShadow_.assign(static_cast<const uint8_t*>(ptr), static_cast<const uint8_t*>(ptr) + sz);
                    std::ofstream ofs(currentSrmPath_, std::ios::binary | std::ios::trunc);
                    if (ofs) {
                        ofs.write(reinterpret_cast<const char*>(sramShadow_.data()), static_cast<std::streamsize>(sz));
                    }
                }
            }
        }
    }

    return frameCounter_ != before;
}

void LibretroCore::setInputMask(uint32_t mask) {
    inputMask_.store(mask, std::memory_order_relaxed);
}

bool LibretroCore::loadSrm() {
    if (!gameLoaded_.load() || !fnGetMemoryData_ || !fnGetMemorySize_ || currentSrmPath_.empty()) {
        return false;
    }
    size_t sz = fnGetMemorySize_(RETRO_MEMORY_SAVE_RAM);
    void* ptr = fnGetMemoryData_(RETRO_MEMORY_SAVE_RAM);
    if (!ptr || sz == 0) return false;

    std::ifstream ifs(currentSrmPath_, std::ios::binary | std::ios::ate);
    if (!ifs) return false;
    std::streamsize fsz = ifs.tellg();
    ifs.seekg(0, std::ios::beg);
    size_t toRead = std::min(sz, static_cast<size_t>(fsz));
    if (toRead > 0) {
        ifs.read(reinterpret_cast<char*>(ptr), static_cast<std::streamsize>(toRead));
        sramShadow_.assign(static_cast<const uint8_t*>(ptr), static_cast<const uint8_t*>(ptr) + sz);
        ALOGI("Loaded SRAM (%zu bytes) from %s", toRead, currentSrmPath_.c_str());
        return true;
    }
    return false;
}

bool LibretroCore::saveSrm() {
    if (!gameLoaded_.load() || !fnGetMemoryData_ || !fnGetMemorySize_ || currentSrmPath_.empty()) {
        return false;
    }
    size_t sz = fnGetMemorySize_(RETRO_MEMORY_SAVE_RAM);
    void* ptr = fnGetMemoryData_(RETRO_MEMORY_SAVE_RAM);
    if (!ptr || sz == 0) return false;

    std::ofstream ofs(currentSrmPath_, std::ios::binary | std::ios::trunc);
    if (!ofs) return false;
    ofs.write(reinterpret_cast<const char*>(ptr), static_cast<std::streamsize>(sz));
    sramShadow_.assign(static_cast<const uint8_t*>(ptr), static_cast<const uint8_t*>(ptr) + sz);
    return ofs.good();
}

bool LibretroCore::saveStateToFile(const std::string& statePath) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!gameLoaded_.load() || !fnSerializeSize_ || !fnSerialize_) return false;

    size_t sz = fnSerializeSize_();
    if (sz == 0) return false;

    std::vector<uint8_t> raw(sz);
    if (!fnSerialize_(raw.data(), sz)) {
        ALOGE("retro_serialize failed");
        return false;
    }

    uLongf compBound = compressBound(static_cast<uLong>(sz));
    std::vector<uint8_t> comp(compBound);
    if (compress2(comp.data(), &compBound, raw.data(), static_cast<uLong>(sz), Z_BEST_SPEED) != Z_OK) {
        // Fallback: save uncompressed
        std::ofstream ofs(statePath, std::ios::binary | std::ios::trunc);
        if (!ofs) return false;
        ofs.write(reinterpret_cast<const char*>(raw.data()), static_cast<std::streamsize>(sz));
        return ofs.good();
    }

    std::ofstream ofs(statePath, std::ios::binary | std::ios::trunc);
    if (!ofs) return false;
    const char magic[4] = {'G', 'B', 'S', '1'};
    uint32_t rawSize32 = static_cast<uint32_t>(sz);
    ofs.write(magic, 4);
    ofs.write(reinterpret_cast<const char*>(&rawSize32), sizeof(rawSize32));
    ofs.write(reinterpret_cast<const char*>(comp.data()), static_cast<std::streamsize>(compBound));
    return ofs.good();
}

bool LibretroCore::loadStateFromFile(const std::string& statePath) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!gameLoaded_.load() || !fnUnserialize_) return false;

    std::ifstream ifs(statePath, std::ios::binary | std::ios::ate);
    if (!ifs) return false;
    std::streamsize fsz = ifs.tellg();
    if (fsz <= 0) return false;
    ifs.seekg(0, std::ios::beg);

    std::vector<uint8_t> fileData(static_cast<size_t>(fsz));
    if (!ifs.read(reinterpret_cast<char*>(fileData.data()), fsz)) return false;

    const uint8_t* statePtr = fileData.data();
    size_t stateLen = fileData.size();
    std::vector<uint8_t> raw;

    if (fileData.size() >= 8 && std::memcmp(fileData.data(), "GBS1", 4) == 0) {
        uint32_t rawSize32 = 0;
        std::memcpy(&rawSize32, fileData.data() + 4, sizeof(rawSize32));
        if (rawSize32 == 0 || rawSize32 > 64 * 1024 * 1024) return false;
        raw.resize(rawSize32);
        uLongf destLen = rawSize32;
        if (uncompress(raw.data(), &destLen, fileData.data() + 8, static_cast<uLong>(fileData.size() - 8)) != Z_OK) {
            ALOGE("Failed to uncompress save state");
            return false;
        }
        statePtr = raw.data();
        stateLen = destLen;
    }

    // Preserve in-game SRAM across manual/auto state load when enabled
    std::vector<uint8_t> preservedSram;
    if (keepSaveDataOnLoadState_.load() && fnGetMemoryData_ && fnGetMemorySize_) {
        size_t sramSz = fnGetMemorySize_(RETRO_MEMORY_SAVE_RAM);
        void* sramPtr = fnGetMemoryData_(RETRO_MEMORY_SAVE_RAM);
        if (sramPtr && sramSz > 0) {
            preservedSram.assign(static_cast<const uint8_t*>(sramPtr),
                                 static_cast<const uint8_t*>(sramPtr) + sramSz);
        }
    }

    bool ok = fnUnserialize_(statePtr, stateLen);
    if (ok && !preservedSram.empty() && fnGetMemoryData_ && fnGetMemorySize_) {
        size_t sramSz = fnGetMemorySize_(RETRO_MEMORY_SAVE_RAM);
        void* sramPtr = fnGetMemoryData_(RETRO_MEMORY_SAVE_RAM);
        if (sramPtr && sramSz == preservedSram.size()) {
            std::memcpy(sramPtr, preservedSram.data(), sramSz);
            sramShadow_ = preservedSram;
            if (!currentSrmPath_.empty()) {
                std::ofstream ofs(currentSrmPath_, std::ios::binary | std::ios::trunc);
                if (ofs) {
                    ofs.write(reinterpret_cast<const char*>(sramShadow_.data()),
                              static_cast<std::streamsize>(sramSz));
                }
            }
            ALOGI("Preserved %zu bytes of SRAM across save state load", sramSz);
        }
    }
    return ok;
}

bool LibretroCore::pushRewindSnapshot() {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!gameLoaded_.load() || !fnSerializeSize_ || !fnSerialize_) return false;

    size_t sz = fnSerializeSize_();
    if (sz == 0) return false;
    std::vector<uint8_t> raw(sz);
    if (!fnSerialize_(raw.data(), sz)) return false;

    uLongf compBound = compressBound(static_cast<uLong>(sz));
    RewindSnapshot snap;
    snap.rawSize = static_cast<uint32_t>(sz);
    snap.compressed.resize(compBound);
    if (compress2(snap.compressed.data(), &compBound, raw.data(), static_cast<uLong>(sz), Z_BEST_SPEED) != Z_OK) {
        return false;
    }
    snap.compressed.resize(compBound);

    while (rewindQueue_.size() >= maxRewindSnapshots_) {
        rewindQueue_.pop_front();
    }
    rewindQueue_.push_back(std::move(snap));
    return true;
}

void LibretroCore::setMaxRewindSnapshots(int maxSnapshots) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    maxRewindSnapshots_ = static_cast<size_t>(std::clamp(maxSnapshots, 20, 240));
    while (rewindQueue_.size() > maxRewindSnapshots_) {
        rewindQueue_.pop_front();
    }
}

bool LibretroCore::stepRewind() {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!gameLoaded_.load() || !fnUnserialize_ || rewindQueue_.empty()) return false;

    RewindSnapshot snap = std::move(rewindQueue_.back());
    rewindQueue_.pop_back();

    std::vector<uint8_t> raw(snap.rawSize);
    uLongf destLen = snap.rawSize;
    if (uncompress(raw.data(), &destLen, snap.compressed.data(), static_cast<uLong>(snap.compressed.size())) != Z_OK) {
        return false;
    }
    if (!fnUnserialize_(raw.data(), destLen)) {
        return false;
    }
    // Step 1 frame to render the rewound state immediately
    if (fnRun_) {
        fnRun_();
    }
    return true;
}

void LibretroCore::clearRewind() {
    std::lock_guard<std::mutex> lock(emuMutex_);
    rewindQueue_.clear();
}

int LibretroCore::getRewindCount() const {
    std::lock_guard<std::mutex> lock(emuMutex_);
    return static_cast<int>(rewindQueue_.size());
}

void LibretroCore::applyCheats(const std::vector<std::string>& codes) {
    std::lock_guard<std::mutex> lock(emuMutex_);
    if (!gameLoaded_.load() || !fnCheatReset_ || !fnCheatSet_) return;

    // CRITICAL: mGBA ignores the `enabled` flag in retro_cheat_set; must reset first and only set active codes.
    fnCheatReset_();
    for (unsigned i = 0; i < static_cast<unsigned>(codes.size()); ++i) {
        if (!codes[i].empty()) {
            fnCheatSet_(i, true, codes[i].c_str());
        }
    }
    ALOGI("Applied %zu active cheat codes", codes.size());
}

bool LibretroCore::copyLatestFrame(
    std::vector<uint8_t>& outRgba,
    uint32_t& outW,
    uint32_t& outH,
    uint64_t& outFrameId,
    float outAmbient4x3[12]
) {
    std::lock_guard<std::mutex> lock(frameMutex_);
    if (frameW_ == 0 || frameH_ == 0 || rgbaFrame_.empty()) return false;
    outW = frameW_;
    outH = frameH_;
    outFrameId = frameCounter_;
    outRgba = rgbaFrame_;
    if (outAmbient4x3) {
        std::memcpy(outAmbient4x3, ambient4x3_, sizeof(ambient4x3_));
    }
    return true;
}

// Static trampolines
bool LibretroCore::envCallback(unsigned cmd, void* data) {
    return g_instance ? g_instance->handleEnv(cmd, data) : false;
}

void LibretroCore::videoCallback(const void* data, unsigned width, unsigned height, size_t pitch) {
    if (g_instance) g_instance->handleVideo(data, width, height, pitch);
}

void LibretroCore::audioSampleCallback(int16_t left, int16_t right) {
    if (g_instance) {
        int16_t pair[2] = {left, right};
        g_instance->handleAudioBatch(pair, 1);
    }
}

size_t LibretroCore::audioBatchCallback(const int16_t* data, size_t frames) {
    if (g_instance) g_instance->handleAudioBatch(data, frames);
    return frames;
}

void LibretroCore::inputPollCallback() {
    // Input mask is updated atomically from Android input thread
}

int16_t LibretroCore::inputStateCallback(unsigned port, unsigned device, unsigned index, unsigned id) {
    if (!g_instance || port != 0) return 0;
    if ((device & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD || index != 0) return 0;
    uint32_t mask = g_instance->inputMask_.load(std::memory_order_relaxed);
    if (id == RETRO_DEVICE_ID_JOYPAD_MASK) {
        return static_cast<int16_t>(mask & 0xFFFFu);
    }
    if (id < 16) {
        return (mask & (1u << id)) ? 1 : 0;
    }
    return 0;
}

void LibretroCore::logPrintfCallback(enum retro_log_level level, const char* fmt, ...) {
    char buf[512];
    va_list args;
    va_start(args, fmt);
    vsnprintf(buf, sizeof(buf), fmt, args);
    va_end(args);
    if (level >= RETRO_LOG_ERROR) {
        ALOGE("[core] %s", buf);
    } else if (level == RETRO_LOG_WARN) {
        ALOGW("[core] %s", buf);
    }
}

bool LibretroCore::handleEnv(unsigned cmd, void* data) {
    switch (cmd) {
        case RETRO_ENVIRONMENT_GET_OVERSCAN: {
            if (data) *static_cast<bool*>(data) = false;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_CAN_DUPE: {
            if (data) *static_cast<bool*>(data) = true;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            auto fmt = *static_cast<const enum retro_pixel_format*>(data);
            if (fmt == RETRO_PIXEL_FORMAT_0RGB1555 ||
                fmt == RETRO_PIXEL_FORMAT_XRGB8888 ||
                fmt == RETRO_PIXEL_FORMAT_RGB565) {
                pixelFormat_ = fmt;
                ALOGI("Core pixel format set to %d", static_cast<int>(fmt));
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY: {
            if (data) {
                *static_cast<const char**>(data) = systemDir_.c_str();
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_CORE_ASSETS_DIRECTORY: {
            if (data) {
                *static_cast<const char**>(data) = saveDir_.c_str();
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            auto* var = static_cast<struct retro_variable*>(data);
            if (!var || !var->key) return false;
            auto it = variables_.find(var->key);
            if (it != variables_.end()) {
                var->value = it->second.c_str();
                return true;
            }
            var->value = nullptr;
            return false;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: {
            if (data) {
                *static_cast<bool*>(data) = varUpdated_;
                varUpdated_ = false;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE: {
            if (data) {
                static_cast<struct retro_log_callback*>(data)->log = logPrintfCallback;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS: {
            useInputBitmasks_ = true;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_INPUT_DEVICE_CAPABILITIES: {
            if (data) {
                *static_cast<uint64_t*>(data) = (1ULL << RETRO_DEVICE_JOYPAD);
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO: {
            if (data) {
                const auto* av = static_cast<const struct retro_system_av_info*>(data);
                if (av->timing.fps > 1.0) targetFps_ = av->timing.fps;
                if (av->timing.sample_rate > 1000.0) sampleRate_ = av->timing.sample_rate;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_SET_GEOMETRY:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
        case RETRO_ENVIRONMENT_SET_VARIABLES:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL:
        case RETRO_ENVIRONMENT_SET_SUPPORT_ACHIEVEMENTS:
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
        case RETRO_ENVIRONMENT_SET_PERFORMANCE_LEVEL:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
        case RETRO_ENVIRONMENT_SET_SERIALIZATION_QUIRKS:
            return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION: {
            if (data) *static_cast<unsigned*>(data) = 2;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_LANGUAGE: {
            if (data) *static_cast<unsigned*>(data) = 14; // RETRO_LANGUAGE_CHINESE_SIMPLIFIED
            return true;
        }
        default:
            return false;
    }
}

void LibretroCore::handleVideo(const void* data, unsigned width, unsigned height, size_t pitch) {
    if (suppressVideo_ || !data || width == 0 || height == 0) return;

    std::lock_guard<std::mutex> lock(frameMutex_);
    frameW_ = width;
    frameH_ = height;
    const size_t totalBytes = static_cast<size_t>(width) * height * 4;
    if (rgbaFrame_.size() != totalBytes) {
        rgbaFrame_.resize(totalBytes);
    }

    const uint8_t* srcBytes = static_cast<const uint8_t*>(data);
    uint8_t* dst = rgbaFrame_.data();

    if (pixelFormat_ == RETRO_PIXEL_FORMAT_RGB565) {
        for (unsigned y = 0; y < height; ++y) {
            const uint16_t* row = reinterpret_cast<const uint16_t*>(srcBytes + y * pitch);
            uint8_t* outRow = dst + y * width * 4;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = row[x];
                uint8_t r = static_cast<uint8_t>((p >> 11) & 0x1F);
                uint8_t g = static_cast<uint8_t>((p >> 5) & 0x3F);
                uint8_t b = static_cast<uint8_t>(p & 0x1F);
                outRow[x * 4 + 0] = static_cast<uint8_t>((r << 3) | (r >> 2));
                outRow[x * 4 + 1] = static_cast<uint8_t>((g << 2) | (g >> 4));
                outRow[x * 4 + 2] = static_cast<uint8_t>((b << 3) | (b >> 2));
                outRow[x * 4 + 3] = 255;
            }
        }
    } else if (pixelFormat_ == RETRO_PIXEL_FORMAT_XRGB8888) {
        for (unsigned y = 0; y < height; ++y) {
            const uint32_t* row = reinterpret_cast<const uint32_t*>(srcBytes + y * pitch);
            uint8_t* outRow = dst + y * width * 4;
            for (unsigned x = 0; x < width; ++x) {
                uint32_t p = row[x];
                outRow[x * 4 + 0] = static_cast<uint8_t>((p >> 16) & 0xFF);
                outRow[x * 4 + 1] = static_cast<uint8_t>((p >> 8) & 0xFF);
                outRow[x * 4 + 2] = static_cast<uint8_t>(p & 0xFF);
                outRow[x * 4 + 3] = 255;
            }
        }
    } else {
        // 0RGB1555
        for (unsigned y = 0; y < height; ++y) {
            const uint16_t* row = reinterpret_cast<const uint16_t*>(srcBytes + y * pitch);
            uint8_t* outRow = dst + y * width * 4;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t p = row[x];
                uint8_t r = static_cast<uint8_t>((p >> 10) & 0x1F);
                uint8_t g = static_cast<uint8_t>((p >> 5) & 0x1F);
                uint8_t b = static_cast<uint8_t>(p & 0x1F);
                outRow[x * 4 + 0] = static_cast<uint8_t>((r << 3) | (r >> 2));
                outRow[x * 4 + 1] = static_cast<uint8_t>((g << 3) | (g >> 2));
                outRow[x * 4 + 2] = static_cast<uint8_t>((b << 3) | (b >> 2));
                outRow[x * 4 + 3] = 255;
            }
        }
    }

    // Fast 4-quadrant ambient color sampling (for Ambilight bezel)
    uint32_t sums[4][3] = {};
    uint32_t cnts[4] = {};
    const unsigned halfW = width / 2;
    const unsigned halfH = height / 2;
    for (unsigned y = 0; y < height; y += 8) {
        const uint8_t* row = dst + y * width * 4;
        int qy = (y < halfH) ? 0 : 2; // top=0..1, bottom=2..3 (matches GL TL/TR/BL/BR after Y mapping)
        for (unsigned x = 0; x < width; x += 8) {
            int qx = (x < halfW) ? 0 : 1;
            int q = qy + qx;
            sums[q][0] += row[x * 4 + 0];
            sums[q][1] += row[x * 4 + 1];
            sums[q][2] += row[x * 4 + 2];
            cnts[q]++;
        }
    }
    for (int q = 0; q < 4; ++q) {
        float denom = cnts[q] > 0 ? (cnts[q] * 255.0f) : 1.0f;
        ambient4x3_[q * 3 + 0] = sums[q][0] / denom;
        ambient4x3_[q * 3 + 1] = sums[q][1] / denom;
        ambient4x3_[q * 3 + 2] = sums[q][2] / denom;
    }

    frameCounter_++;
}

void LibretroCore::handleAudioBatch(const int16_t* data, size_t frames) {
    if (suppressAudio_) return;
    if (audioEngine_ && data && frames > 0) {
        audioEngine_->pushFrames(data, frames);
    }
}
