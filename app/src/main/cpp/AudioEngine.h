#pragma once

#include <aaudio/AAudio.h>
#include <atomic>
#include <cstdint>
#include <vector>

class AudioEngine {
public:
    AudioEngine();
    ~AudioEngine();

    bool start(int32_t sampleRate);
    void stop();
    void setPaused(bool paused);
    void setMuted(bool muted);
    void pushFrames(const int16_t* stereoFrames, size_t frameCount);
    void clearBuffer();

private:
    static aaudio_data_callback_result_t dataCallback(
        AAudioStream* stream,
        void* userData,
        void* audioData,
        int32_t numFrames
    );
    static void errorCallback(
        AAudioStream* stream,
        void* userData,
        aaudio_result_t error
    );

    AAudioStream* stream_ = nullptr;
    int32_t sampleRate_ = 32768;
    std::atomic<bool> paused_{false};
    std::atomic<bool> muted_{false};

    // Lock-free SPSC ring buffer holding interleaved stereo int16 samples
    static constexpr size_t kCapacitySamples = 32768 * 2; // ~1s stereo at 32kHz
    std::vector<int16_t> ring_;
    std::atomic<size_t> readIdx_{0};
    std::atomic<size_t> writeIdx_{0};
};
