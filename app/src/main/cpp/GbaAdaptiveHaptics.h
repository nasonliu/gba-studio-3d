#pragma once

#include "GbaLayerExtractor.h"

#include <atomic>
#include <cstddef>
#include <cstdint>

struct HapticPulseEvent {
    bool triggered = false;
    uint8_t strength = 0;   // 0..255 amplitude
    uint8_t durationMs = 0; // 26..105 ms pulse width
    uint8_t reasonMask = 0; // bit0=PPU shake, bit1=BLDY flash, bit2=PSG Ch4 / audio transient
};

/**
 * Universal GBA hardware-signal haptics synthesizer:
 * Combines PPU BG0..BG3 screen-shake reversals, BLDY brightness hit-flashes,
 * and PSG Channel 4 noise + low-passed PCM bass transients to synthesize crisp,
 * low-fatigue HD haptics for any GBA cartridge lacking native rumble hardware.
 */
class GbaAdaptiveHaptics {
public:
    GbaAdaptiveHaptics() = default;

    void reset();
    void setConfig(bool enabled, float intensity, bool suppressForNativeCart);
    void setNativeRumbleActive(bool active);

    void ingestAudioBatch(const int16_t* stereoPcm, size_t frames, double sampleRate);
    HapticPulseEvent stepFrame(const GbaPpuMemoryView& mem);

private:
    std::atomic<bool> enabled_{true};
    std::atomic<float> intensity_{0.65f};
    std::atomic<bool> suppressForNativeCart_{false};

    // PPU BG scroll-shake tracking
    bool hasPrevBg_[4] = {};
    uint16_t prevHofs_[4] = {};
    uint16_t prevVofs_[4] = {};
    int prevDx_[4] = {};
    int prevDy_[4] = {};
    int zeroDxFrames_[4] = {};
    int zeroDyFrames_[4] = {};
    uint8_t shakeReversalHist_[6] = {};
    float shakeAmpHist_[6] = {};
    int shakeHistIdx_ = 0;

    // BLDY brighten-flash tracking
    bool hasPrevBld_ = false;
    int prevEffectiveEvy_ = 0;
    int whiteHoldFrames_ = 0;

    // PSG Ch4 hardware noise register tracking
    bool hasPrevPsg4_ = false;
    int prevPsg4Vol_ = 0;
    bool prevPsg4Trig_ = false;

    // Audio bass-transient envelope state (1-pole LPF ~140Hz)
    float lpfState_ = 0.0f;
    double frameBassEnergySum_ = 0.0;
    size_t frameBassSamples_ = 0;
    float emaBass_ = 0.05f;
    float prevBassRms_ = 0.0f;

    // Impulse refractory gating
    int cooldownFrames_ = 0;
    float lastTriggeredStrength_ = 0.0f;
};
