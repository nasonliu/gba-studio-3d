#pragma once

#include "libretro.h"
#include "AudioEngine.h"
#include "GbaAdaptiveHaptics.h"
#include "GbaLayerExtractor.h"

#include <atomic>
#include <cstdint>
#include <deque>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>

struct RewindSnapshot {
    uint32_t rawSize = 0;
    std::vector<uint8_t> compressed;
};

class LibretroCore {
public:
    LibretroCore();
    ~LibretroCore();

    void setDirectories(const std::string& systemDir, const std::string& saveDir);
    void setAudioEngine(AudioEngine* audio);

    bool loadCore(const std::string& soPath);
    void unloadCore();

    bool loadGame(const std::string& romPath, const std::string& srmPath, bool skipBios);
    void unloadGame();
    void resetGame();

    // Steps one frame; returns true if frame was produced
    bool runFrame(bool allowRunAhead = true);

    void setInputMask(uint32_t mask);
    void setVariable(const std::string& key, const std::string& value);
    void setKeepSaveDataOnLoadState(bool keep);
    void setRunAheadFrames(int frames);
    void setRtcOffsetHours(int offsetHours, int baseTzOffsetMinutes);
    void setSolarSensorLevel(int level);
    void setSensorValues(
        float ax, float ay, float az,
        float gx, float gy, float gz,
        float illuminance
    );
    int32_t consumeRumblePacked();
    void setAdaptiveHapticsConfig(bool enabled, float intensity, bool suppressForNativeCart);
    void setHd2dEnabled(bool enabled);
    bool isHd2dMultiLayerActive() const;
    Hd2dDiagnostics getHd2dDiagnostics() const;
    bool copyLatestHd2dLayers(Hd2dLayerFrame& outLayers, uint64_t& outFrameId);

    // State & Rewind
    bool saveStateToFile(const std::string& statePath);
    bool loadStateFromFile(const std::string& statePath);
    bool pushRewindSnapshot();
    bool stepRewind();
    void clearRewind();
    int getRewindCount() const;
    void setMaxRewindSnapshots(int maxSnapshots);

    // Cheats
    void applyCheats(const std::vector<std::string>& codes);

    // SRAM
    bool loadSrm();
    bool saveSrm();

    // Thread-safe copy of latest 240x160 RGBA8888 frame + 4-corner ambient colors
    bool copyLatestFrame(
        std::vector<uint8_t>& outRgba,
        uint32_t& outW,
        uint32_t& outH,
        uint64_t& outFrameId,
        float outAmbient4x3[12]
    );

    bool isGameLoaded() const { return gameLoaded_.load(); }
    double getTargetFps() const { return targetFps_; }
    double getSampleRate() const { return sampleRate_; }

    // Singleton trampoline for libretro C callbacks
    static LibretroCore* instance();

private:
    static bool envCallback(unsigned cmd, void* data);
    static void videoCallback(const void* data, unsigned width, unsigned height, size_t pitch);
    static void audioSampleCallback(int16_t left, int16_t right);
    static size_t audioBatchCallback(const int16_t* data, size_t frames);
    static void inputPollCallback();
    static int16_t inputStateCallback(unsigned port, unsigned device, unsigned index, unsigned id);
    static void logPrintfCallback(enum retro_log_level level, const char* fmt, ...);
    static bool setSensorStateCallback(unsigned port, enum retro_sensor_action action, unsigned rate);
    static float getSensorInputCallback(unsigned port, unsigned id);
    static bool setRumbleStateCallback(unsigned port, enum retro_rumble_effect effect, uint16_t strength);

    bool handleEnv(unsigned cmd, void* data);
    void handleVideo(const void* data, unsigned width, unsigned height, size_t pitch);
    void handleAudioBatch(const int16_t* data, size_t frames);
    void resetSensorAndLayerStateLocked();
    void extractHd2dLayersLocked();

    void* dlHandle_ = nullptr;
    AudioEngine* audioEngine_ = nullptr;

    // Libretro symbols
    void (*fnInit_)(void) = nullptr;
    void (*fnDeinit_)(void) = nullptr;
    unsigned (*fnApiVersion_)(void) = nullptr;
    void (*fnGetSystemInfo_)(struct retro_system_info*) = nullptr;
    void (*fnGetSystemAvInfo_)(struct retro_system_av_info*) = nullptr;
    void (*fnSetEnvironment_)(retro_environment_t) = nullptr;
    void (*fnSetVideoRefresh_)(retro_video_refresh_t) = nullptr;
    void (*fnSetAudioSample_)(retro_audio_sample_t) = nullptr;
    void (*fnSetAudioSampleBatch_)(retro_audio_sample_batch_t) = nullptr;
    void (*fnSetInputPoll_)(retro_input_poll_t) = nullptr;
    void (*fnSetInputState_)(retro_input_state_t) = nullptr;
    void (*fnSetControllerPortDevice_)(unsigned, unsigned) = nullptr;
    void (*fnReset_)(void) = nullptr;
    void (*fnRun_)(void) = nullptr;
    size_t (*fnSerializeSize_)(void) = nullptr;
    bool (*fnSerialize_)(void*, size_t) = nullptr;
    bool (*fnUnserialize_)(const void*, size_t) = nullptr;
    void (*fnCheatReset_)(void) = nullptr;
    void (*fnCheatSet_)(unsigned, bool, const char*) = nullptr;
    bool (*fnLoadGame_)(const struct retro_game_info*) = nullptr;
    void (*fnUnloadGame_)(void) = nullptr;
    void* (*fnGetMemoryData_)(unsigned) = nullptr;
    size_t (*fnGetMemorySize_)(unsigned) = nullptr;

    std::string systemDir_;
    std::string saveDir_;
    std::string currentRomPath_;
    std::string currentSrmPath_;
    std::vector<uint8_t> loadedRomBuffer_;

    std::atomic<bool> coreLoaded_{false};
    std::atomic<bool> gameLoaded_{false};
    std::atomic<uint32_t> inputMask_{0};
    bool useInputBitmasks_ = false;
    bool varUpdated_ = true;

    enum retro_pixel_format pixelFormat_ = RETRO_PIXEL_FORMAT_RGB565;
    double targetFps_ = 59.7275;
    double sampleRate_ = 32768.0;

    std::unordered_map<std::string, std::string> variables_;
    std::vector<uint8_t> sramShadow_;
    uint32_t framesSinceSrmFlush_ = 0;

    mutable std::mutex emuMutex_;

    // Framebuffer transfer
    std::mutex frameMutex_;
    std::vector<uint8_t> rgbaFrame_;
    uint32_t frameW_ = 240;
    uint32_t frameH_ = 160;
    uint64_t frameCounter_ = 0;
    float ambient4x3_[12] = {};

    // Rewind ring buffer (configurable capacity for 3GB/4GB devices)
    size_t maxRewindSnapshots_ = 120;
    std::deque<RewindSnapshot> rewindQueue_;

    // SRAM protection on load-state, single-instance Run-Ahead, and RTC timezone offset
    std::atomic<bool> keepSaveDataOnLoadState_{true};
    std::atomic<int> runAheadFrames_{0};
    bool suppressVideo_ = false;
    bool suppressAudio_ = false;
    std::vector<uint8_t> runAheadBuf_;

    bool origTzCaptured_ = false;
    bool origTzSet_ = false;
    std::string origTzValue_;

    // Gyroscope, Accelerometer & Illuminance atomics (updated from Android sensor thread)
    std::atomic<float> accelX_{0.0f};
    std::atomic<float> accelY_{0.0f};
    std::atomic<float> accelZ_{0.0f};
    std::atomic<float> gyroX_{0.0f};
    std::atomic<float> gyroY_{0.0f};
    std::atomic<float> gyroZ_{0.0f};
    std::atomic<float> illuminance_{0.0f};
    std::atomic<uint32_t> sensorEnabledMask_{0};

    // Rumble motor & adaptive universal haptics state (consumed by Android UI/emu loop)
    std::atomic<uint16_t> rumbleStrong_{0};
    std::atomic<uint16_t> rumbleWeak_{0};
    std::atomic<bool> rumbleDirty_{false};
    std::atomic<bool> nativeRumbleCartSeen_{false};
    std::atomic<uint32_t> pendingAdaptivePulse_{0};
    GbaAdaptiveHaptics adaptiveHaptics_;

    // GBA PPU live memory map & HD-2D multi-scroll-layer extraction
    GbaPpuMemoryView ppuMem_;
    GbaLayerExtractor layerExtractor_;
    std::atomic<bool> hd2dEnabled_{true};
    std::atomic<bool> hd2dMultiLayerActive_{false};
    std::vector<uint8_t> gtSnapshot_;
    Hd2dLayerFrame scratchLayers_;
    mutable std::mutex layerMutex_;
    Hd2dLayerFrame latestLayers_;
    Hd2dDiagnostics latestDiag_{};
    uint64_t latestLayersFrameId_{0};
};
