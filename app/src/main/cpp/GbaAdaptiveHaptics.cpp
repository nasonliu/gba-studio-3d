#include "GbaAdaptiveHaptics.h"

#include <algorithm>
#include <cmath>
#include <cstring>

namespace {

inline uint16_t readIoU16(const uint8_t* io, size_t byteOffset) {
    return static_cast<uint16_t>(io[byteOffset]) |
           (static_cast<uint16_t>(io[byteOffset + 1]) << 8);
}

inline int wrapDelta9(int cur, int prev) {
    int d = (cur - prev) & 0x1FF;
    if (d > 256) d -= 512;
    return d;
}

} // namespace

void GbaAdaptiveHaptics::reset() {
    std::memset(hasPrevBg_, 0, sizeof(hasPrevBg_));
    std::memset(prevHofs_, 0, sizeof(prevHofs_));
    std::memset(prevVofs_, 0, sizeof(prevVofs_));
    std::memset(prevDx_, 0, sizeof(prevDx_));
    std::memset(prevDy_, 0, sizeof(prevDy_));
    std::memset(zeroDxFrames_, 0, sizeof(zeroDxFrames_));
    std::memset(zeroDyFrames_, 0, sizeof(zeroDyFrames_));
    std::memset(shakeReversalHist_, 0, sizeof(shakeReversalHist_));
    std::memset(shakeAmpHist_, 0, sizeof(shakeAmpHist_));
    shakeHistIdx_ = 0;

    hasPrevBld_ = false;
    prevEffectiveEvy_ = 0;
    whiteHoldFrames_ = 0;

    hasPrevPsg4_ = false;
    prevPsg4Vol_ = 0;
    prevPsg4Trig_ = false;

    lpfState_ = 0.0f;
    frameBassEnergySum_ = 0.0;
    frameBassSamples_ = 0;
    emaBass_ = 0.05f;
    prevBassRms_ = 0.0f;

    cooldownFrames_ = 0;
    lastTriggeredStrength_ = 0.0f;
}

void GbaAdaptiveHaptics::setConfig(bool enabled, float intensity, bool suppressForNativeCart) {
    enabled_.store(enabled, std::memory_order_relaxed);
    intensity_.store(std::clamp(intensity, 0.2f, 1.0f), std::memory_order_relaxed);
    suppressForNativeCart_.store(suppressForNativeCart, std::memory_order_relaxed);
}

void GbaAdaptiveHaptics::setNativeRumbleActive(bool active) {
    suppressForNativeCart_.store(active, std::memory_order_relaxed);
}

void GbaAdaptiveHaptics::ingestAudioBatch(const int16_t* stereoPcm, size_t frames, double sampleRate) {
    if (!stereoPcm || frames == 0) return;
    const float sr = static_cast<float>(sampleRate > 4000.0 ? sampleRate : 32768.0);
    const float alpha = 1.0f - std::exp(-2.0f * 3.14159265f * 140.0f / sr);

    double energy = 0.0;
    float lpf = lpfState_;
    for (size_t i = 0; i < frames; ++i) {
        float mono = (static_cast<float>(stereoPcm[i * 2]) + static_cast<float>(stereoPcm[i * 2 + 1])) * (0.5f / 32768.0f);
        lpf += alpha * (mono - lpf);
        energy += static_cast<double>(lpf) * static_cast<double>(lpf);
    }
    lpfState_ = lpf;
    frameBassEnergySum_ += energy;
    frameBassSamples_ += frames;
}

HapticPulseEvent GbaAdaptiveHaptics::stepFrame(const GbaPpuMemoryView& mem) {
    HapticPulseEvent out{};

    float shakeCue = 0.0f;
    float flashCue = 0.0f;
    float psgNoiseCue = 0.0f;
    float audioCue = 0.0f;

    // 1. PPU screen-shake & BLDY hit-flash & PSG Ch4 analysis
    if (mem.io && mem.ioLen >= 0x60) {
        uint16_t dispcnt = readIoU16(mem.io, 0x00);
        int bgMode = dispcnt & 0x7;
        bool forcedBlank = (dispcnt & (1u << 7)) != 0;

        bool frameReversal = false;
        float frameShakeAmp = 0.0f;

        if (!forcedBlank && bgMode <= 1) {
            for (int bg = 0; bg < 4; ++bg) {
                if (bgMode == 1 && bg >= 2) continue;
                if ((dispcnt & (1u << (8 + bg))) == 0) {
                    hasPrevBg_[bg] = false;
                    prevDx_[bg] = 0;
                    prevDy_[bg] = 0;
                    continue;
                }
                uint16_t hofs = readIoU16(mem.io, static_cast<size_t>(0x10 + bg * 4)) & 0x1FFu;
                uint16_t vofs = readIoU16(mem.io, static_cast<size_t>(0x12 + bg * 4)) & 0x1FFu;
                if (!hasPrevBg_[bg]) {
                    hasPrevBg_[bg] = true;
                    prevHofs_[bg] = hofs;
                    prevVofs_[bg] = vofs;
                    continue;
                }
                int dx = wrapDelta9(hofs, prevHofs_[bg]);
                int dy = wrapDelta9(vofs, prevVofs_[bg]);
                prevHofs_[bg] = hofs;
                prevVofs_[bg] = vofs;

                // Ignore room warps / huge teleportation
                if (std::abs(dx) > 20 || std::abs(dy) > 20) {
                    prevDx_[bg] = 0;
                    prevDy_[bg] = 0;
                    zeroDxFrames_[bg] = 0;
                    zeroDyFrames_[bg] = 0;
                    continue;
                }

                if (dx != 0) {
                    if (prevDx_[bg] != 0 && ((dx < 0 && prevDx_[bg] > 0) || (dx > 0 && prevDx_[bg] < 0))) {
                        frameReversal = true;
                        frameShakeAmp = std::max(frameShakeAmp, static_cast<float>(std::max(std::abs(dx), std::abs(prevDx_[bg]))));
                    }
                    prevDx_[bg] = dx;
                    zeroDxFrames_[bg] = 0;
                } else if (++zeroDxFrames_[bg] >= 2) {
                    prevDx_[bg] = 0;
                }

                if (dy != 0) {
                    if (prevDy_[bg] != 0 && ((dy < 0 && prevDy_[bg] > 0) || (dy > 0 && prevDy_[bg] < 0))) {
                        frameReversal = true;
                        frameShakeAmp = std::max(frameShakeAmp, static_cast<float>(std::max(std::abs(dy), std::abs(prevDy_[bg]))));
                    }
                    prevDy_[bg] = dy;
                    zeroDyFrames_[bg] = 0;
                } else if (++zeroDyFrames_[bg] >= 2) {
                    prevDy_[bg] = 0;
                }
            }
        }

        shakeReversalHist_[shakeHistIdx_] = frameReversal ? 1 : 0;
        shakeAmpHist_[shakeHistIdx_] = frameShakeAmp;
        shakeHistIdx_ = (shakeHistIdx_ + 1) % 6;

        int revCount = 0;
        float maxAmp = 0.0f;
        for (int k = 0; k < 6; ++k) {
            if (shakeReversalHist_[k] != 0) {
                revCount++;
                maxAmp = std::max(maxAmp, shakeAmpHist_[k]);
            }
        }
        if (revCount >= 2 && maxAmp >= 1.0f) {
            shakeCue = std::clamp(maxAmp / 8.0f, 0.35f, 1.0f);
        }

        // BLDY sharp brighten flash cue
        uint16_t bldcnt = readIoU16(mem.io, 0x50);
        uint16_t bldy = readIoU16(mem.io, 0x54);
        int bldMode = (bldcnt >> 6) & 0x3;
        int evy = std::min(16, static_cast<int>(bldy & 0x1Fu));
        int effectiveEvy = (bldMode == 2) ? evy : 0;
        if (hasPrevBld_ && whiteHoldFrames_ == 0 && (effectiveEvy - prevEffectiveEvy_) >= 5) {
            flashCue = std::clamp(static_cast<float>(effectiveEvy - prevEffectiveEvy_) / 14.0f, 0.38f, 0.90f);
        }
        if (effectiveEvy >= 12) {
            whiteHoldFrames_++;
        } else {
            whiteHoldFrames_ = 0;
        }
        prevEffectiveEvy_ = effectiveEvy;
        hasPrevBld_ = true;

        // PSG Ch4 hardware noise trigger / heavy explosion cue
        if (mem.ioLen >= 0x86) {
            uint16_t soundcntX = readIoU16(mem.io, 0x84);
            bool masterOn = (soundcntX & 0x0080u) != 0;
            bool ch4Active = (soundcntX & 0x0008u) != 0;
            uint16_t ch4Env = readIoU16(mem.io, 0x78);
            uint16_t ch4Ctrl = readIoU16(mem.io, 0x7C);
            int vol = (ch4Env >> 12) & 0xF;
            int shift = (ch4Ctrl >> 4) & 0xF;
            bool trig = (ch4Ctrl & 0x8000u) != 0;
            if (masterOn && ch4Active && vol >= 10 && shift >= 4) {
                if (!hasPrevPsg4_ || (vol - prevPsg4Vol_) >= 4 || (trig && !prevPsg4Trig_)) {
                    psgNoiseCue = std::clamp(static_cast<float>(vol - 7) / 8.0f, 0.30f, 0.85f);
                }
            }
            hasPrevPsg4_ = true;
            prevPsg4Vol_ = vol;
            prevPsg4Trig_ = trig;
        }
    }

    // 2. Low-passed audio bass transient cue
    if (frameBassSamples_ > 0) {
        float bassRms = std::sqrt(static_cast<float>(frameBassEnergySum_ / static_cast<double>(frameBassSamples_)));
        frameBassEnergySum_ = 0.0;
        frameBassSamples_ = 0;

        if (bassRms > std::max(0.20f, emaBass_ * 2.45f) && (bassRms - prevBassRms_) > 0.13f) {
            audioCue = std::clamp((bassRms - emaBass_) * 2.2f, 0.32f, 0.92f);
        }
        emaBass_ += 0.035f * (bassRms - emaBass_);
        prevBassRms_ = bassRms;
    }

    if (cooldownFrames_ > 0) {
        cooldownFrames_--;
    }

    if (!enabled_.load(std::memory_order_relaxed) || suppressForNativeCart_.load(std::memory_order_relaxed)) {
        return out;
    }

    const float audioOrPsgCue = std::max(psgNoiseCue, audioCue);
    uint8_t reasons = 0;
    if (shakeCue >= 0.25f) reasons |= 0x01;
    if (flashCue >= 0.25f) reasons |= 0x02;
    if (audioOrPsgCue >= 0.25f) reasons |= 0x04;

    int activeCueCount = ((reasons & 1) ? 1 : 0) + ((reasons & 2) ? 1 : 0) + ((reasons & 4) ? 1 : 0);
    float rawStrength = std::max({shakeCue, flashCue, audioOrPsgCue});
    if (activeCueCount >= 2) {
        rawStrength = std::min(1.0f, rawStrength + 0.15f);
    }

    if (rawStrength >= 0.30f && (cooldownFrames_ == 0 || rawStrength > lastTriggeredStrength_ * 1.45f)) {
        const float userInt = intensity_.load(std::memory_order_relaxed);
        const float scaled = std::clamp(rawStrength * (0.35f + 0.65f * userInt), 0.18f, 1.0f);
        out.triggered = true;
        out.strength = static_cast<uint8_t>(std::clamp(static_cast<int>(std::lround(scaled * 255.0f)), 55, 255));
        out.durationMs = static_cast<uint8_t>(std::clamp(static_cast<int>(std::lround(26.0f + scaled * 74.0f)), 26, 105));
        out.reasonMask = reasons;
        cooldownFrames_ = 5;
        lastTriggeredStrength_ = rawStrength;
    }

    return out;
}
