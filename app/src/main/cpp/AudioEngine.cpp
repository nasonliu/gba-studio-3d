#include "AudioEngine.h"
#include <android/log.h>
#include <algorithm>
#include <cstring>

#define LOG_TAG "GbaAudio"
#define ALOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define ALOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

AudioEngine::AudioEngine() : ring_(kCapacitySamples, 0) {}

AudioEngine::~AudioEngine() {
    stop();
}

bool AudioEngine::start(int32_t sampleRate) {
    if (sampleRate <= 0) sampleRate = 32768;
    if (stream_ && sampleRate_ == sampleRate) {
        AAudioStream_requestStart(stream_);
        return true;
    }
    stop();
    sampleRate_ = sampleRate;

    AAudioStreamBuilder* builder = nullptr;
    aaudio_result_t res = AAudio_createStreamBuilder(&builder);
    if (res != AAUDIO_OK || !builder) {
        ALOGE("Failed to create AAudioStreamBuilder: %d", res);
        return false;
    }

    AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setSampleRate(builder, sampleRate_);
    AAudioStreamBuilder_setChannelCount(builder, 2);
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
#if __ANDROID_API__ >= 28
    AAudioStreamBuilder_setUsage(builder, AAUDIO_USAGE_GAME);
    AAudioStreamBuilder_setContentType(builder, AAUDIO_CONTENT_TYPE_SONIFICATION);
#endif
    AAudioStreamBuilder_setDataCallback(builder, dataCallback, this);
    AAudioStreamBuilder_setErrorCallback(builder, errorCallback, this);

    res = AAudioStreamBuilder_openStream(builder, &stream_);
    AAudioStreamBuilder_delete(builder);

    if (res != AAUDIO_OK || !stream_) {
        ALOGE("Failed to open AAudio stream: %d", res);
        stream_ = nullptr;
        return false;
    }

    int32_t framesPerBurst = AAudioStream_getFramesPerBurst(stream_);
    AAudioStream_setBufferSizeInFrames(stream_, std::max(framesPerBurst * 3, 512));

    res = AAudioStream_requestStart(stream_);
    if (res != AAUDIO_OK) {
        ALOGE("Failed to start AAudio stream: %d", res);
        stop();
        return false;
    }

    ALOGI("AAudio started at %d Hz (burst=%d)", sampleRate_, framesPerBurst);
    return true;
}

void AudioEngine::stop() {
    if (stream_) {
        AAudioStream_requestStop(stream_);
        AAudioStream_close(stream_);
        stream_ = nullptr;
    }
    clearBuffer();
}

void AudioEngine::setPaused(bool paused) {
    paused_.store(paused, std::memory_order_relaxed);
    if (paused) {
        clearBuffer();
    }
}

void AudioEngine::setMuted(bool muted) {
    muted_.store(muted, std::memory_order_relaxed);
}

void AudioEngine::clearBuffer() {
    readIdx_.store(0, std::memory_order_release);
    writeIdx_.store(0, std::memory_order_release);
}

void AudioEngine::pushFrames(const int16_t* stereoFrames, size_t frameCount) {
    if (!stereoFrames || frameCount == 0 || paused_.load(std::memory_order_relaxed)) {
        return;
    }
    const size_t samples = frameCount * 2;
    size_t w = writeIdx_.load(std::memory_order_relaxed);
    size_t r = readIdx_.load(std::memory_order_acquire);

    size_t avail = kCapacitySamples - (w - r) - 2;
    if (samples > avail) {
        // Drop oldest samples on overflow to keep low latency without blocking emulation thread
        size_t drop = samples - avail;
        if (drop & 1u) drop++;
        readIdx_.store(r + drop, std::memory_order_release);
    }

    for (size_t i = 0; i < samples; ++i) {
        ring_[(w + i) % kCapacitySamples] = stereoFrames[i];
    }
    writeIdx_.store(w + samples, std::memory_order_release);
}

aaudio_data_callback_result_t AudioEngine::dataCallback(
    AAudioStream* /*stream*/,
    void* userData,
    void* audioData,
    int32_t numFrames
) {
    auto* self = static_cast<AudioEngine*>(userData);
    auto* out = static_cast<int16_t*>(audioData);
    const size_t needed = static_cast<size_t>(numFrames) * 2;

    if (self->paused_.load(std::memory_order_relaxed) ||
        self->muted_.load(std::memory_order_relaxed)) {
        std::memset(out, 0, needed * sizeof(int16_t));
        // Still drain ring if muted (fast-forward)
        if (self->muted_.load(std::memory_order_relaxed)) {
            self->readIdx_.store(self->writeIdx_.load(std::memory_order_acquire), std::memory_order_release);
        }
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }

    size_t r = self->readIdx_.load(std::memory_order_relaxed);
    size_t w = self->writeIdx_.load(std::memory_order_acquire);
    size_t available = w - r;
    size_t toCopy = std::min(needed, available);

    for (size_t i = 0; i < toCopy; ++i) {
        out[i] = self->ring_[(r + i) % kCapacitySamples];
    }
    self->readIdx_.store(r + toCopy, std::memory_order_release);

    if (toCopy < needed) {
        std::memset(out + toCopy, 0, (needed - toCopy) * sizeof(int16_t));
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

void AudioEngine::errorCallback(
    AAudioStream* /*stream*/,
    void* userData,
    aaudio_result_t error
) {
    ALOGE("AAudio stream error callback: %d", error);
    auto* self = static_cast<AudioEngine*>(userData);
    if (error == AAUDIO_ERROR_DISCONNECTED) {
        self->clearBuffer();
    }
}
