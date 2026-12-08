#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <vector>

struct GbaPpuMemoryView {
    const uint8_t* io = nullptr;
    size_t ioLen = 0;      // 0x04000000
    const uint8_t* pram = nullptr;
    size_t pramLen = 0;    // 0x05000000
    const uint8_t* vram = nullptr;
    size_t vramLen = 0;    // 0x06000000
    const uint8_t* oam = nullptr;
    size_t oamLen = 0;     // 0x07000000

    bool valid() const {
        return io && ioLen >= 0x60 &&
               pram && pramLen >= 0x400 &&
               vram && vramLen >= 0x18000 &&
               oam && oamLen >= 0x400;
    }
};

struct Hd2dDiagnostics {
    bool ppuValid = false;
    int bgMode = -1;
    int activeBgCount = 0;
    int activeOamBuckets = 0;
    int planeCount = 0;
    float avgError = 0.0f;
    float matchRatio = 0.0f;
    bool multiLayerActive = false;
    int activeLightCount = 0;
    bool waterDetected = false;
};

struct Hd2dPointLight {
    float x = 0.5f;
    float y = 0.5f;
    float z = 0.0f;
    float radius = 0.25f;
    float r = 1.0f;
    float g = 0.85f;
    float b = 0.65f;
    float intensity = 0.0f;
};

struct Hd2dLayerFrame {
    static constexpr uint32_t kMargin = 24;
    static constexpr uint32_t kWidth = 240 + kMargin * 2;   // 288
    static constexpr uint32_t kHeight = 160 + kMargin * 2;  // 208
    static constexpr int kMaxPlanes = 4;
    static constexpr int kMaxLights = 6;

    bool useMultiLayer = false;
    int planeCount = 0;
    int lightCount = 0;
    float planeZ[kMaxPlanes] = {-0.28f, -0.11f, 0.0f, 0.14f};
    float planeCocBias[kMaxPlanes] = {0.85f, 0.35f, 0.0f, 0.22f};
    bool planeIsHud[kMaxPlanes] = {false, false, false, false};
    std::array<std::vector<uint8_t>, kMaxPlanes> planes;
    std::array<std::vector<uint8_t>, kMaxPlanes> surfaceMasks; // 288x208 R8: 0=matte, 1..127=lava/emissive, 128..255=water
    std::array<Hd2dPointLight, kMaxLights> lights{};
};

class GbaLayerExtractor {
public:
    GbaLayerExtractor() = default;

    void reset();

    // Extracts up to 4 overscanned depth planes from live GBA PPU memory maps and validates
    // against mGBA's ground-truth 240x160 RGBA framebuffer with hysteresis fallback.
    void extract(
        const GbaPpuMemoryView& mem,
        const uint8_t* groundTruthRgba,
        uint32_t gtW,
        uint32_t gtH,
        Hd2dLayerFrame& outFrame
    );

    Hd2dDiagnostics lastDiagnostics() const { return lastDiag_; }

private:
    void updateTemporalAnimHeat(const GbaPpuMemoryView& mem);
    bool verifyAgainstGroundTruth(
        const Hd2dLayerFrame& frame,
        const uint8_t* groundTruthRgba,
        uint32_t gtW,
        uint32_t gtH,
        float& outAvgErr,
        float& outMatchRatio
    ) const;

    int goodStreak_ = 0;
    int badStreak_ = 0;
    bool activeMultiLayer_ = false;
    Hd2dDiagnostics lastDiag_{};
    std::vector<uint8_t> hudProbeBuf_;

    uint16_t prevBgPram_[256] = {};
    uint8_t pramAnimHeat_[256] = {};
    uint32_t prevBgTileHash_[2048] = {};
    uint8_t tileAnimHeat_[2048] = {};
    uint32_t extractFrameIndex_ = 0;
    bool hasPrevAnimSnapshot_ = false;

    std::array<Hd2dPointLight, Hd2dLayerFrame::kMaxLights> trackedLights_{};
    std::array<float, Hd2dLayerFrame::kMaxLights> trackedLightLife_{};
};
