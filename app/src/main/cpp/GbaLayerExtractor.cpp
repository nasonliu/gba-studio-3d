#include "GbaLayerExtractor.h"

#include <algorithm>
#include <cmath>
#include <cstring>

namespace {

constexpr int kGbaW = 240;
constexpr int kGbaH = 160;
constexpr int kMargin = static_cast<int>(Hd2dLayerFrame::kMargin);
constexpr int kLayerW = static_cast<int>(Hd2dLayerFrame::kWidth);
constexpr int kLayerH = static_cast<int>(Hd2dLayerFrame::kHeight);
constexpr size_t kLayerPixels = static_cast<size_t>(kLayerW) * kLayerH;
constexpr size_t kLayerBytes = kLayerPixels * 4;

uint8_t classifyBgSurfaceMask(uint8_t r, uint8_t g, uint8_t b, bool isAnimated) {
    if (!isAnimated) return 0;
    int maxC = std::max({r, g, b});
    int minC = std::min({r, g, b});
    int sat = maxC - minC;
    if (b >= r + 20 && (static_cast<int>(b) + g) >= static_cast<int>(r) * 2 + 24 && b >= 72 && sat >= 22) {
        return 220; // Animated water surface
    }
    if (r >= 180 && static_cast<int>(r) >= static_cast<int>(b) + 80 && sat >= 68 && g >= 50) {
        return 96; // Emissive lava / magma / fire floor
    }
    if ((g >= 205 || b >= 205) && sat >= 75 && (static_cast<int>(r) + g + b) >= 420) {
        return 84; // Emissive magic / crystal floor
    }
    return 0;
}

inline uint32_t hash32ByteTile(const uint8_t* p) {
    uint32_t h = 2166136261u;
    for (int i = 0; i < 8; ++i) {
        uint32_t w = static_cast<uint32_t>(p[i * 4 + 0]) |
                     (static_cast<uint32_t>(p[i * 4 + 1]) << 8) |
                     (static_cast<uint32_t>(p[i * 4 + 2]) << 16) |
                     (static_cast<uint32_t>(p[i * 4 + 3]) << 24);
        h ^= w;
        h *= 16777619u;
    }
    return h;
}

inline uint16_t readU16(const uint8_t* p, size_t byteOffset) {
    return static_cast<uint16_t>(p[byteOffset]) |
           (static_cast<uint16_t>(p[byteOffset + 1]) << 8);
}

inline int16_t readS16(const uint8_t* p, size_t byteOffset) {
    return static_cast<int16_t>(readU16(p, byteOffset));
}

inline int32_t readS28(const uint8_t* p, size_t byteOffset) {
    uint32_t raw = static_cast<uint32_t>(p[byteOffset]) |
                   (static_cast<uint32_t>(p[byteOffset + 1]) << 8) |
                   (static_cast<uint32_t>(p[byteOffset + 2]) << 16) |
                   (static_cast<uint32_t>(p[byteOffset + 3]) << 24);
    int32_t signed28 = static_cast<int32_t>(raw << 4) >> 4;
    return signed28;
}

inline void bgr555ToRgba(
    uint16_t color,
    uint8_t alpha,
    int fadeMode,
    int evy,
    uint8_t& outR,
    uint8_t& outG,
    uint8_t& outB,
    uint8_t& outA
) {
    int r5 = color & 0x1F;
    int g5 = (color >> 5) & 0x1F;
    int b5 = (color >> 10) & 0x1F;
    int r = (r5 << 3) | (r5 >> 2);
    int g = (g5 << 3) | (g5 >> 2);
    int b = (b5 << 3) | (b5 >> 2);

    if (fadeMode == 2 && evy > 0) {
        r += ((255 - r) * evy) >> 4;
        g += ((255 - g) * evy) >> 4;
        b += ((255 - b) * evy) >> 4;
    } else if (fadeMode == 3 && evy > 0) {
        r -= (r * evy) >> 4;
        g -= (g * evy) >> 4;
        b -= (b * evy) >> 4;
    }

    outR = static_cast<uint8_t>(std::clamp(r, 0, 255));
    outG = static_cast<uint8_t>(std::clamp(g, 0, 255));
    outB = static_cast<uint8_t>(std::clamp(b, 0, 255));
    outA = alpha;
}

inline void compositePixelOver(uint8_t* dst, uint8_t r, uint8_t g, uint8_t b, uint8_t a) {
    if (a == 0) return;
    if (a == 255 || dst[3] == 0) {
        dst[0] = r;
        dst[1] = g;
        dst[2] = b;
        dst[3] = a;
        return;
    }
    int invA = 255 - a;
    dst[0] = static_cast<uint8_t>((r * a + dst[0] * invA + 127) / 255);
    dst[1] = static_cast<uint8_t>((g * a + dst[1] * invA + 127) / 255);
    dst[2] = static_cast<uint8_t>((b * a + dst[2] * invA + 127) / 255);
    int outA = a + ((dst[3] * invA + 127) / 255);
    dst[3] = static_cast<uint8_t>(std::min(255, outA));
}

struct DrawBucket {
    enum Kind { BACKDROP = 0, BG = 1, OAM = 2 };
    Kind kind = BACKDROP;
    int bgIndex = -1;
    int prio = 3;
};

static constexpr int kObjWidths[3][4] = {
    {8, 16, 32, 64},  // Square
    {16, 32, 32, 64}, // Horizontal
    {8, 8, 16, 32}    // Vertical
};

static constexpr int kObjHeights[3][4] = {
    {8, 16, 32, 64},  // Square
    {8, 8, 16, 32},   // Horizontal
    {16, 32, 32, 64}  // Vertical
};

void renderBackdrop(
    const GbaPpuMemoryView& mem,
    int bldMode,
    uint16_t firstTargetMask,
    int evy,
    uint8_t* dstPlane
) {
    uint16_t col = readU16(mem.pram, 0);
    int fade = ((firstTargetMask & (1u << 5)) != 0) ? bldMode : 0;
    uint8_t r = 0, g = 0, b = 0, a = 255;
    bgr555ToRgba(col, 255, fade, evy, r, g, b, a);
    uint32_t px32 = static_cast<uint32_t>(r) |
                    (static_cast<uint32_t>(g) << 8) |
                    (static_cast<uint32_t>(b) << 16) |
                    (static_cast<uint32_t>(a) << 24);
    uint32_t* out32 = reinterpret_cast<uint32_t*>(dstPlane);
    std::fill_n(out32, static_cast<size_t>(kLayerW) * kLayerH, px32);
}

struct WindowConfig {
    bool enabled = false;
    bool win0En = false;
    bool win1En = false;
    int w0x1 = 0, w0x2 = 0, w0y1 = 0, w0y2 = 0;
    int w1x1 = 0, w1x2 = 0, w1y1 = 0, w1y2 = 0;
    uint8_t win0Mask = 0x3F;
    uint8_t win1Mask = 0x3F;
    uint8_t winOutMask = 0x3F;

    static WindowConfig fromIo(const uint8_t* io, uint16_t dispcnt) {
        WindowConfig wc;
        wc.win0En = (dispcnt & (1u << 13)) != 0;
        wc.win1En = (dispcnt & (1u << 14)) != 0;
        wc.enabled = wc.win0En || wc.win1En;
        if (!wc.enabled) return wc;

        uint16_t win0H = readU16(io, 0x40);
        uint16_t win1H = readU16(io, 0x42);
        uint16_t win0V = readU16(io, 0x44);
        uint16_t win1V = readU16(io, 0x46);
        uint16_t winIn = readU16(io, 0x48);
        uint16_t winOut = readU16(io, 0x4A);

        wc.w0x1 = (win0H >> 8) & 0xFF;
        wc.w0x2 = win0H & 0xFF;
        wc.w0y1 = (win0V >> 8) & 0xFF;
        wc.w0y2 = win0V & 0xFF;

        wc.w1x1 = (win1H >> 8) & 0xFF;
        wc.w1x2 = win1H & 0xFF;
        wc.w1y1 = (win1V >> 8) & 0xFF;
        wc.w1y2 = win1V & 0xFF;

        wc.win0Mask = static_cast<uint8_t>(winIn & 0x3Fu);
        wc.win1Mask = static_cast<uint8_t>((winIn >> 8) & 0x3Fu);
        wc.winOutMask = static_cast<uint8_t>(winOut & 0x3Fu);
        return wc;
    }

    static inline bool inRange(int v, int start, int end) {
        if (start == end) return false;
        return (start < end) ? (v >= start && v < end) : (v >= start || v < end);
    }

    inline uint8_t maskAtLayerPx(int lx, int ly) const {
        if (!enabled) return 0x3F;
        int sx = std::clamp(lx - kMargin, 0, kGbaW - 1);
        int sy = std::clamp(ly - kMargin, 0, kGbaH - 1);
        if (win0En && inRange(sx, w0x1, w0x2) && inRange(sy, w0y1, w0y2)) {
            return win0Mask;
        }
        if (win1En && inRange(sx, w1x1, w1x2) && inRange(sy, w1y1, w1y2)) {
            return win1Mask;
        }
        return winOutMask;
    }
};

void renderTiledBg(
    const GbaPpuMemoryView& mem,
    int bg,
    int bldMode,
    uint16_t firstTargetMask,
    uint16_t secondTargetMask,
    int eva,
    int evy,
    const WindowConfig& win,
    uint8_t* dstPlane,
    uint8_t* dstMaskPlane = nullptr,
    const uint8_t* tileAnimHeat = nullptr,
    const uint8_t* pramAnimHeat = nullptr
) {
    uint16_t cnt = readU16(mem.io, static_cast<size_t>(0x08 + bg * 2));
    uint32_t charBase = ((cnt >> 2) & 0x3u) * 0x4000u;
    bool is8bpp = (cnt & 0x0080u) != 0;
    uint32_t screenBase = ((cnt >> 8) & 0x1Fu) * 0x800u;
    uint32_t sizeCode = (cnt >> 14) & 0x3u;

    int mapW = (sizeCode & 1u) ? 512 : 256;
    int mapH = (sizeCode & 2u) ? 512 : 256;
    int hBlocks = (mapW > 256) ? 2 : 1;

    int hofs = readU16(mem.io, static_cast<size_t>(0x10 + bg * 4)) & 0x1FF;
    int vofs = readU16(mem.io, static_cast<size_t>(0x12 + bg * 4)) & 0x1FF;

    bool isFirstTarget = (firstTargetMask & (1u << bg)) != 0;
    int fade = isFirstTarget ? bldMode : 0;
    uint8_t layerAlpha = 255;
    if (bldMode == 1 && isFirstTarget && (secondTargetMask != 0)) {
        layerAlpha = static_cast<uint8_t>(std::clamp((eva * 255) >> 4, 40, 255));
    }
    const uint8_t bgWinBit = static_cast<uint8_t>(1u << bg);

    for (int ly = 0; ly < kLayerH; ++ly) {
        int wy = (ly - kMargin + vofs) & (mapH - 1);
        int blockY = (wy >> 8) & 1;
        int ty = (wy >> 3) & 31;
        int py = wy & 7;
        uint8_t* rowDst = dstPlane + static_cast<size_t>(ly) * kLayerW * 4;

        for (int lx = 0; lx < kLayerW; ++lx) {
            if (win.enabled && (win.maskAtLayerPx(lx, ly) & bgWinBit) == 0) continue;

            int wx = (lx - kMargin + hofs) & (mapW - 1);
            int blockX = (wx >> 8) & 1;
            int tx = (wx >> 3) & 31;
            int sb = blockY * hBlocks + blockX;

            size_t entryAddr = (screenBase + static_cast<size_t>(sb) * 2048u +
                                static_cast<size_t>(ty * 32 + tx) * 2u) & 0xFFFFu;

            uint16_t entry = readU16(mem.vram, entryAddr);
            uint32_t tileNum = entry & 0x3FFu;
            bool hflip = (entry & 0x0400u) != 0;
            bool vflip = (entry & 0x0800u) != 0;
            uint32_t palBank = (entry >> 12) & 0xFu;

            int px = hflip ? (7 - (wx & 7)) : (wx & 7);
            int pty = vflip ? (7 - py) : py;

            uint8_t colorIdx = 0;
            uint16_t bgr = 0;
            size_t resolvedTileAddr = 0;
            uint16_t resolvedPalIdx = 0;
            if (is8bpp) {
                size_t tileAddr = charBase + tileNum * 64u + static_cast<size_t>(pty * 8 + px);
                if (tileAddr >= 0x10000u) continue;
                colorIdx = mem.vram[tileAddr];
                if (colorIdx == 0) continue;
                resolvedTileAddr = tileAddr;
                resolvedPalIdx = colorIdx;
                bgr = readU16(mem.pram, static_cast<size_t>(colorIdx) * 2u);
            } else {
                size_t tileAddr = charBase + tileNum * 32u + static_cast<size_t>(pty * 4 + (px >> 1));
                if (tileAddr >= 0x10000u) continue;
                uint8_t packed = mem.vram[tileAddr];
                colorIdx = (px & 1) ? (packed >> 4) : (packed & 0x0Fu);
                if (colorIdx == 0) continue;
                resolvedTileAddr = tileAddr;
                resolvedPalIdx = static_cast<uint16_t>(palBank * 16u + colorIdx);
                bgr = readU16(mem.pram, static_cast<size_t>(resolvedPalIdx) * 2u);
            }

            uint8_t r = 0, g = 0, b = 0, a = layerAlpha;
            bgr555ToRgba(bgr, layerAlpha, fade, evy, r, g, b, a);
            compositePixelOver(rowDst + lx * 4, r, g, b, a);

            if (dstMaskPlane && tileAnimHeat && pramAnimHeat) {
                uint32_t tileSlot = static_cast<uint32_t>((resolvedTileAddr >> 5) & 2047u);
                bool anim = (tileAnimHeat[tileSlot] >= 2) || (pramAnimHeat[resolvedPalIdx & 255u] >= 2);
                uint8_t m = classifyBgSurfaceMask(r, g, b, anim);
                if (a >= 192 || m > 0) {
                    dstMaskPlane[static_cast<size_t>(ly) * kLayerW + lx] = m;
                }
            }
        }
    }
}

void renderAffineBg2(
    const GbaPpuMemoryView& mem,
    int bldMode,
    uint16_t firstTargetMask,
    uint16_t secondTargetMask,
    int eva,
    int evy,
    const WindowConfig& win,
    uint8_t* dstPlane
) {
    uint16_t cnt = readU16(mem.io, 0x0C);
    uint32_t charBase = ((cnt >> 2) & 0x3u) * 0x4000u;
    uint32_t screenBase = ((cnt >> 8) & 0x1Fu) * 0x800u;
    bool wraparound = (cnt & (1u << 13)) != 0;
    uint32_t sizeCode = (cnt >> 14) & 0x3u;
    int mapDim = 128 << sizeCode; // 128, 256, 512, 1024
    int tilesPerRow = mapDim >> 3;

    int32_t pa = readS16(mem.io, 0x20);
    int32_t pb = readS16(mem.io, 0x22);
    int32_t pc = readS16(mem.io, 0x24);
    int32_t pd = readS16(mem.io, 0x26);
    int32_t refX = readS28(mem.io, 0x28);
    int32_t refY = readS28(mem.io, 0x2C);

    bool isFirstTarget = (firstTargetMask & (1u << 2)) != 0;
    int fade = isFirstTarget ? bldMode : 0;
    uint8_t layerAlpha = 255;
    if (bldMode == 1 && isFirstTarget && (secondTargetMask != 0)) {
        layerAlpha = static_cast<uint8_t>(std::clamp((eva * 255) >> 4, 40, 255));
    }

    for (int ly = 0; ly < kLayerH; ++ly) {
        int sy = ly - kMargin;
        int32_t rowX = refX + pb * sy;
        int32_t rowY = refY + pd * sy;
        uint8_t* rowDst = dstPlane + static_cast<size_t>(ly) * kLayerW * 4;

        for (int lx = 0; lx < kLayerW; ++lx) {
            if (win.enabled && (win.maskAtLayerPx(lx, ly) & (1u << 2)) == 0) continue;
            int sx = lx - kMargin;
            int tx = (rowX + pa * sx) >> 8;
            int ty = (rowY + pc * sx) >> 8;
            if (wraparound) {
                tx &= (mapDim - 1);
                ty &= (mapDim - 1);
            } else if (tx < 0 || ty < 0 || tx >= mapDim || ty >= mapDim) {
                continue;
            }

            size_t mapAddr = screenBase + static_cast<size_t>((ty >> 3) * tilesPerRow + (tx >> 3));
            if (mapAddr >= 0x10000u) continue;
            uint32_t tileNum = mem.vram[mapAddr];
            size_t tileAddr = charBase + tileNum * 64u + static_cast<size_t>((ty & 7) * 8 + (tx & 7));
            if (tileAddr >= 0x10000u) continue;
            uint8_t colorIdx = mem.vram[tileAddr];
            if (colorIdx == 0) continue;

            uint16_t bgr = readU16(mem.pram, static_cast<size_t>(colorIdx) * 2u);
            uint8_t r = 0, g = 0, b = 0, a = layerAlpha;
            bgr555ToRgba(bgr, layerAlpha, fade, evy, r, g, b, a);
            compositePixelOver(rowDst + lx * 4, r, g, b, a);
        }
    }
}

void renderOamBucket(
    const GbaPpuMemoryView& mem,
    int targetPrio,
    bool obj1D,
    int bldMode,
    uint16_t firstTargetMask,
    int eva,
    int evy,
    const WindowConfig& win,
    uint8_t* dstPlane,
    std::vector<Hd2dPointLight>* outCandidates = nullptr,
    float planeZ = 0.0f,
    bool skipHudEdges = true
) {
    int objFade = ((firstTargetMask & (1u << 4)) != 0) ? bldMode : 0;

    // GBA lower OAM index has higher priority; render back-to-front (127 -> 0)
    for (int i = 127; i >= 0; --i) {
        size_t oamOff = static_cast<size_t>(i) * 8u;
        uint16_t attr0 = readU16(mem.oam, oamOff + 0);
        uint16_t attr1 = readU16(mem.oam, oamOff + 2);
        uint16_t attr2 = readU16(mem.oam, oamOff + 4);

        bool rotScale = (attr0 & 0x0100u) != 0;
        bool doubleOrDisable = (attr0 & 0x0200u) != 0;
        if (!rotScale && doubleOrDisable) continue;

        uint32_t objMode = (attr0 >> 10) & 0x3u;
        if (objMode == 2u || objMode == 3u) continue;

        int prio = static_cast<int>((attr2 >> 10) & 0x3u);
        if (prio != targetPrio) continue;

        uint32_t shape = (attr0 >> 14) & 0x3u;
        uint32_t size = (attr1 >> 14) & 0x3u;
        if (shape >= 3u) continue;

        int wPx = kObjWidths[shape][size];
        int hPx = kObjHeights[shape][size];
        bool doubleSize = rotScale && doubleOrDisable;
        int boxW = doubleSize ? (wPx * 2) : wPx;
        int boxH = doubleSize ? (hPx * 2) : hPx;

        int sx = static_cast<int>(attr1 & 0x1FFu);
        if (sx >= 384) sx -= 512;
        int sy = static_cast<int>(attr0 & 0xFFu);
        if (sy + boxH > 256 || sy >= 192) sy -= 256;

        int dstX0 = sx + kMargin;
        int dstY0 = sy + kMargin;
        if (dstX0 + boxW <= 0 || dstX0 >= kLayerW || dstY0 + boxH <= 0 || dstY0 >= kLayerH) {
            continue;
        }

        bool is8bpp = (attr0 & 0x2000u) != 0;
        uint32_t tileNum = attr2 & 0x3FFu;
        uint32_t palBank = (attr2 >> 12) & 0xFu;

        uint8_t spriteAlpha = 255;
        if (objMode == 1u) {
            spriteAlpha = static_cast<uint8_t>(std::clamp((eva * 255) >> 4, 48, 235));
        }

        int32_t pa = 256, pb = 0, pc = 0, pd = 256;
        if (rotScale) {
            uint32_t matIdx = (attr1 >> 9) & 0x1Fu;
            size_t matBase = static_cast<size_t>(matIdx) * 32u;
            pa = readS16(mem.oam, matBase + 6u);
            pb = readS16(mem.oam, matBase + 14u);
            pc = readS16(mem.oam, matBase + 22u);
            pd = readS16(mem.oam, matBase + 30u);
        }

        bool hflip = !rotScale && ((attr1 & 0x1000u) != 0);
        bool vflip = !rotScale && ((attr1 & 0x2000u) != 0);

        int yStart = std::max(0, dstY0);
        int yEnd = std::min(kLayerH, dstY0 + boxH);
        int xStart = std::max(0, dstX0);
        int xEnd = std::min(kLayerW, dstX0 + boxW);

        int halfBoxW = boxW >> 1;
        int halfBoxH = boxH >> 1;
        int halfW = wPx >> 1;
        int halfH = hPx >> 1;
        int tilesW = wPx >> 3;

        int opaqueCount = 0;
        int emissiveCount = 0;
        uint64_t lumaSum = 0;
        uint64_t wSumR = 0, wSumG = 0, wSumB = 0;
        uint64_t totalR = 0, totalG = 0, totalB = 0;

        for (int ly = yStart; ly < yEnd; ++ly) {
            int localY = ly - dstY0;
            uint8_t* rowDst = dstPlane + static_cast<size_t>(ly) * kLayerW * 4;
            for (int lx = xStart; lx < xEnd; ++lx) {
                if (win.enabled && (win.maskAtLayerPx(lx, ly) & (1u << 4)) == 0) continue;
                int localX = lx - dstX0;
                int texX = 0;
                int texY = 0;

                if (rotScale) {
                    int dx = localX - halfBoxW;
                    int dy = localY - halfBoxH;
                    texX = ((pa * dx + pb * dy) >> 8) + halfW;
                    texY = ((pc * dx + pd * dy) >> 8) + halfH;
                    if (texX < 0 || texX >= wPx || texY < 0 || texY >= hPx) continue;
                } else {
                    texX = hflip ? (wPx - 1 - localX) : localX;
                    texY = vflip ? (hPx - 1 - localY) : localY;
                }

                int tx = texX >> 3;
                int ty = texY >> 3;
                int px = texX & 7;
                int py = texY & 7;

                uint32_t effTile = 0;
                if (obj1D) {
                    if (is8bpp) {
                        effTile = ((tileNum & ~1u) + static_cast<uint32_t>((ty * tilesW + tx) * 2)) & 0x3FFu;
                    } else {
                        effTile = (tileNum + static_cast<uint32_t>(ty * tilesW + tx)) & 0x3FFu;
                    }
                } else {
                    uint32_t rowTile = ((tileNum & 0x3E0u) + static_cast<uint32_t>(ty * 32)) & 0x3FFu;
                    if (is8bpp) {
                        effTile = rowTile | ((tileNum + static_cast<uint32_t>(tx * 2)) & 0x1Eu);
                    } else {
                        effTile = rowTile | ((tileNum + static_cast<uint32_t>(tx)) & 0x1Fu);
                    }
                }

                uint8_t colorIdx = 0;
                uint16_t bgr = 0;
                if (is8bpp) {
                    size_t addr = 0x10000u + static_cast<size_t>(effTile) * 32u + static_cast<size_t>(py * 8 + px);
                    if (addr >= 0x18000u) continue;
                    colorIdx = mem.vram[addr];
                    if (colorIdx == 0) continue;
                    bgr = readU16(mem.pram, 0x200u + static_cast<size_t>(colorIdx) * 2u);
                } else {
                    size_t addr = 0x10000u + static_cast<size_t>(effTile) * 32u + static_cast<size_t>(py * 4 + (px >> 1));
                    if (addr >= 0x18000u) continue;
                    uint8_t packed = mem.vram[addr];
                    colorIdx = (px & 1) ? (packed >> 4) : (packed & 0x0Fu);
                    if (colorIdx == 0) continue;
                    bgr = readU16(mem.pram, 0x200u + (palBank * 16u + colorIdx) * 2u);
                }

                uint8_t r = 0, g = 0, b = 0, a = spriteAlpha;
                bgr555ToRgba(bgr, spriteAlpha, objFade, evy, r, g, b, a);
                compositePixelOver(rowDst + lx * 4, r, g, b, a);

                if (outCandidates) {
                    int maxC = std::max({r, g, b});
                    int minC = std::min({r, g, b});
                    int sat = maxC - minC;
                    int luma = (77 * r + 150 * g + 29 * b) >> 8;
                    opaqueCount++;
                    lumaSum += static_cast<uint64_t>(luma);
                    totalR += r;
                    totalG += g;
                    totalB += b;
                    if ((maxC >= 220 && sat >= 78) || (objMode == 1u && luma >= 135)) {
                        emissiveCount++;
                        wSumR += r;
                        wSumG += g;
                        wSumB += b;
                    }
                }
            }
        }

        if (outCandidates && opaqueCount >= 10) {
            bool isHudEdge = skipHudEdges && (objMode == 0u) &&
                ((sx < 54 && sy < 28) || (sx > 170 && sy < 40) || (sx > 180 && sy > 134));
            bool tooLargeOpaque = (boxW * boxH > 1800 && objMode == 0u);
            if (isHudEdge || tooLargeOpaque) continue;

            int avgLuma = static_cast<int>(lumaSum / static_cast<uint64_t>(opaqueCount));
            bool qualifies = (objMode == 1u && avgLuma >= 120) ||
                             (emissiveCount * 5 >= opaqueCount && avgLuma >= 150);
            if (!qualifies) continue;

            float cx = (static_cast<float>(sx) + static_cast<float>(boxW) * 0.5f) / static_cast<float>(kGbaW);
            float cy = (static_cast<float>(sy) + static_cast<float>(boxH) * 0.5f) / static_cast<float>(kGbaH);
            if (cx < -0.05f || cx > 1.05f || cy < -0.05f || cy > 1.05f) continue;

            double denom = emissiveCount > 0 ? static_cast<double>(emissiveCount) : static_cast<double>(opaqueCount);
            float cr = static_cast<float>((emissiveCount > 0 ? wSumR : totalR) / (denom * 255.0));
            float cg = static_cast<float>((emissiveCount > 0 ? wSumG : totalG) / (denom * 255.0));
            float cb = static_cast<float>((emissiveCount > 0 ? wSumB : totalB) / (denom * 255.0));
            float cMax = std::max({cr, cg, cb, 0.001f});
            cr /= cMax;
            cg /= cMax;
            cb /= cMax;

            float frac = static_cast<float>(emissiveCount) / static_cast<float>(opaqueCount);
            float baseInt = (objMode == 1u ? 0.65f : 0.48f) + frac * 0.45f;

            Hd2dPointLight pt;
            pt.x = std::clamp(cx, 0.0f, 1.0f);
            pt.y = std::clamp(1.0f - cy, 0.0f, 1.0f);
            pt.z = planeZ;
            pt.radius = std::clamp(0.18f + std::sqrt(static_cast<float>(boxW * boxH)) / 140.0f, 0.20f, 0.42f);
            pt.r = cr;
            pt.g = cg;
            pt.b = cb;
            pt.intensity = std::clamp(baseInt * (static_cast<float>(avgLuma) / 235.0f), 0.35f, 1.05f);
            outCandidates->push_back(pt);
        }
    }
}

bool isHudOverlayPlane(const uint8_t* rgbaPlane) {
    uint32_t opaqueAll = 0;
    uint32_t opaqueEdges = 0;
    for (int y = 0; y < kGbaH; y += 2) {
        const uint8_t* row = rgbaPlane + static_cast<size_t>(y + kMargin) * kLayerW * 4 + kMargin * 4;
        bool inBand = (y < 38 || y >= 116);
        for (int x = 0; x < kGbaW; x += 2) {
            if (row[x * 4 + 3] > 20) {
                opaqueAll++;
                if (inBand) opaqueEdges++;
            }
        }
    }
    const uint32_t sampledTotal = (kGbaW / 2) * (kGbaH / 2); // 120 * 80 = 9600
    float coverage = static_cast<float>(opaqueAll) / static_cast<float>(sampledTotal);
    if (opaqueAll == 0) return false;
    float edgeFraction = static_cast<float>(opaqueEdges) / static_cast<float>(opaqueAll);
    return coverage < 0.36f && edgeFraction >= 0.60f;
}

void padUnpopulatedOverscanEdges(uint8_t* plane, uint8_t* maskPlane = nullptr) {
    constexpr int xMin = kMargin;
    constexpr int xMax = kMargin + kGbaW - 1;
    constexpr int yMin = kMargin;
    constexpr int yMax = kMargin + kGbaH - 1;

    auto isColEdgeSolid = [&](int innerX, int outerX) -> bool {
        int innerOpaque = 0;
        int outerOpaque = 0;
        for (int y = yMin; y <= yMax; y += 2) {
            if (plane[(static_cast<size_t>(y) * kLayerW + innerX) * 4u + 3u] > 20) innerOpaque++;
            if (plane[(static_cast<size_t>(y) * kLayerW + outerX) * 4u + 3u] > 20) outerOpaque++;
        }
        int total = (yMax - yMin + 2) / 2;
        return innerOpaque * 10 >= total * 7 && outerOpaque * 10 <= total * 4;
    };

    auto isRowEdgeSolid = [&](int innerY, int outerY) -> bool {
        int innerOpaque = 0;
        int outerOpaque = 0;
        for (int x = xMin; x <= xMax; x += 2) {
            if (plane[(static_cast<size_t>(innerY) * kLayerW + x) * 4u + 3u] > 20) innerOpaque++;
            if (plane[(static_cast<size_t>(outerY) * kLayerW + x) * 4u + 3u] > 20) outerOpaque++;
        }
        int total = (xMax - xMin + 2) / 2;
        return innerOpaque * 10 >= total * 7 && outerOpaque * 10 <= total * 4;
    };

    const bool padLeft = isColEdgeSolid(xMin, xMin - 2);
    const bool padRight = isColEdgeSolid(xMax, xMax + 2);
    const bool padTop = isRowEdgeSolid(yMin, yMin - 2);
    const bool padBottom = isRowEdgeSolid(yMax, yMax + 2);

    if (padLeft) {
        for (int y = yMin; y <= yMax; ++y) {
            const uint8_t* src = plane + (static_cast<size_t>(y) * kLayerW + xMin) * 4u;
            if (src[3] == 0) continue;
            for (int x = 0; x < xMin; ++x) {
                uint8_t* dst = plane + (static_cast<size_t>(y) * kLayerW + x) * 4u;
                if (dst[3] == 0) {
                    std::memcpy(dst, src, 4);
                    if (maskPlane) maskPlane[static_cast<size_t>(y) * kLayerW + x] = 0;
                }
            }
        }
    }
    if (padRight) {
        for (int y = yMin; y <= yMax; ++y) {
            const uint8_t* src = plane + (static_cast<size_t>(y) * kLayerW + xMax) * 4u;
            if (src[3] == 0) continue;
            for (int x = xMax + 1; x < kLayerW; ++x) {
                uint8_t* dst = plane + (static_cast<size_t>(y) * kLayerW + x) * 4u;
                if (dst[3] == 0) {
                    std::memcpy(dst, src, 4);
                    if (maskPlane) maskPlane[static_cast<size_t>(y) * kLayerW + x] = 0;
                }
            }
        }
    }
    if (padTop) {
        const uint8_t* srcRow = plane + static_cast<size_t>(yMin) * kLayerW * 4u;
        for (int y = 0; y < yMin; ++y) {
            uint8_t* dstRow = plane + static_cast<size_t>(y) * kLayerW * 4u;
            for (int x = 0; x < kLayerW; ++x) {
                if (dstRow[x * 4 + 3] == 0 && srcRow[x * 4 + 3] > 0) {
                    std::memcpy(dstRow + x * 4, srcRow + x * 4, 4);
                    if (maskPlane) maskPlane[static_cast<size_t>(y) * kLayerW + x] = 0;
                }
            }
        }
    }
    if (padBottom) {
        const uint8_t* srcRow = plane + static_cast<size_t>(yMax) * kLayerW * 4u;
        for (int y = yMax + 1; y < kLayerH; ++y) {
            uint8_t* dstRow = plane + static_cast<size_t>(y) * kLayerW * 4u;
            for (int x = 0; x < kLayerW; ++x) {
                if (dstRow[x * 4 + 3] == 0 && srcRow[x * 4 + 3] > 0) {
                    std::memcpy(dstRow + x * 4, srcRow + x * 4, 4);
                    if (maskPlane) maskPlane[static_cast<size_t>(y) * kLayerW + x] = 0;
                }
            }
        }
    }
}

void extractBgLightCandidates(
    const Hd2dLayerFrame& frame,
    int planeCount,
    std::vector<Hd2dPointLight>& outCandidates
) {
    constexpr int kCols = 15;
    constexpr int kRows = 10;
    constexpr int kCell = 16;

    for (int p = 0; p < planeCount; ++p) {
        if (frame.planeIsHud[p]) continue;
        const auto& rgba = frame.planes[p];
        const auto& mask = frame.surfaceMasks[p];
        if (rgba.size() < kLayerBytes || mask.size() < kLayerPixels) continue;

        float cellLuma[kRows * kCols] = {};
        float cellR[kRows * kCols] = {};
        float cellG[kRows * kCols] = {};
        float cellB[kRows * kCols] = {};
        int cellEmissive[kRows * kCols] = {};

        for (int cy = 0; cy < kRows; ++cy) {
            for (int cx = 0; cx < kCols; ++cx) {
                float sumL = 0.0f, sumR = 0.0f, sumG = 0.0f, sumB = 0.0f;
                int emissiveCnt = 0;
                int opaqueCnt = 0;
                int y0 = cy * kCell;
                int x0 = cx * kCell;
                for (int dy = 1; dy < kCell; dy += 2) {
                    int ly = y0 + dy + kMargin;
                    const uint8_t* rowRgba = rgba.data() + static_cast<size_t>(ly) * kLayerW * 4u;
                    const uint8_t* rowMask = mask.data() + static_cast<size_t>(ly) * kLayerW;
                    for (int dx = 1; dx < kCell; dx += 2) {
                        int lx = x0 + dx + kMargin;
                        uint8_t a = rowRgba[lx * 4 + 3];
                        if (a < 32) continue;
                        uint8_t r = rowRgba[lx * 4 + 0];
                        uint8_t g = rowRgba[lx * 4 + 1];
                        uint8_t b = rowRgba[lx * 4 + 2];
                        float luma = 0.299f * r + 0.587f * g + 0.114f * b;
                        sumL += luma;
                        sumR += r;
                        sumG += g;
                        sumB += b;
                        opaqueCnt++;
                        uint8_t m = rowMask[lx];
                        if (m >= 1 && m < 128) {
                            emissiveCnt++;
                        }
                    }
                }
                int idx = cy * kCols + cx;
                float denom = static_cast<float>(std::max(1, opaqueCnt));
                cellLuma[idx] = opaqueCnt >= 8 ? (sumL / denom) : 0.0f;
                cellR[idx] = sumR / denom / 255.0f;
                cellG[idx] = sumG / denom / 255.0f;
                cellB[idx] = sumB / denom / 255.0f;
                cellEmissive[idx] = emissiveCnt;
            }
        }

        for (int cy = 0; cy < kRows; ++cy) {
            for (int cx = 0; cx < kCols; ++cx) {
                int idx = cy * kCols + cx;
                float l = cellLuma[idx];
                if (l < 130.0f && cellEmissive[idx] == 0) continue;

                bool lavaHit = (cellEmissive[idx] * 5 >= 64); // >=20% of 64 sampled pixels
                float nSum = 0.0f;
                int nCnt = 0;
                const int dirs[4][2] = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
                for (const auto& d : dirs) {
                    int nx = cx + d[0];
                    int ny = cy + d[1];
                    if (nx >= 0 && nx < kCols && ny >= 0 && ny < kRows) {
                        nSum += cellLuma[ny * kCols + nx];
                        nCnt++;
                    }
                }
                float nAvg = nCnt > 0 ? (nSum / static_cast<float>(nCnt)) : l;
                bool contrastLamp = (l >= 226.0f) && ((l - nAvg) >= 48.0f);
                if (!lavaHit && !contrastLamp) continue;

                float r = std::max(cellR[idx], 0.05f);
                float g = std::max(cellG[idx], 0.05f);
                float b = std::max(cellB[idx], 0.05f);
                float cMax = std::max({r, g, b, 0.001f});
                Hd2dPointLight pt;
                pt.x = (static_cast<float>(cx) + 0.5f) / static_cast<float>(kCols);
                pt.y = 1.0f - (static_cast<float>(cy) + 0.5f) / static_cast<float>(kRows);
                pt.z = frame.planeZ[p];
                pt.radius = lavaHit ? 0.30f : 0.27f;
                if (contrastLamp && !lavaHit) {
                    // Warm golden daylight / lantern bloom bias
                    pt.r = std::clamp(r / cMax * 0.65f + 0.35f, 0.0f, 1.0f);
                    pt.g = std::clamp(g / cMax * 0.65f + 0.28f, 0.0f, 1.0f);
                    pt.b = std::clamp(b / cMax * 0.55f + 0.14f, 0.0f, 1.0f);
                } else {
                    pt.r = r / cMax;
                    pt.g = g / cMax;
                    pt.b = b / cMax;
                }
                pt.intensity = lavaHit ? 0.68f : std::clamp((l - nAvg) / 145.0f, 0.36f, 0.68f);
                outCandidates.push_back(pt);
            }
        }
    }
}

} // namespace

void GbaLayerExtractor::reset() {
    goodStreak_ = 0;
    badStreak_ = 0;
    activeMultiLayer_ = false;
    lastDiag_ = {};
    std::memset(prevBgPram_, 0, sizeof(prevBgPram_));
    std::memset(pramAnimHeat_, 0, sizeof(pramAnimHeat_));
    std::memset(prevBgTileHash_, 0, sizeof(prevBgTileHash_));
    std::memset(tileAnimHeat_, 0, sizeof(tileAnimHeat_));
    extractFrameIndex_ = 0;
    hasPrevAnimSnapshot_ = false;
    trackedLights_ = {};
    trackedLightLife_.fill(0.0f);
}

void GbaLayerExtractor::updateTemporalAnimHeat(const GbaPpuMemoryView& mem) {
    extractFrameIndex_++;

    // 1. Track palette-cycling entries (0..255 BG PRAM), ignoring whole-screen room fades
    int pramDiffCount = 0;
    uint16_t curPram[256];
    for (int c = 0; c < 256; ++c) {
        curPram[c] = readU16(mem.pram, static_cast<size_t>(c) * 2u);
        if (hasPrevAnimSnapshot_ && curPram[c] != prevBgPram_[c]) {
            pramDiffCount++;
        }
    }
    if (hasPrevAnimSnapshot_ && pramDiffCount > 0 && pramDiffCount <= 44) {
        for (int c = 0; c < 256; ++c) {
            if (curPram[c] != prevBgPram_[c]) {
                pramAnimHeat_[c] = static_cast<uint8_t>(std::min(24, static_cast<int>(pramAnimHeat_[c]) + 6));
            }
        }
    }
    if ((extractFrameIndex_ % 36u) == 0u) {
        for (int c = 0; c < 256; ++c) {
            if (pramAnimHeat_[c] > 0) pramAnimHeat_[c]--;
        }
    }
    std::memcpy(prevBgPram_, curPram, sizeof(curPram));

    // 2. Every 4th frame, hash all 2048 32-byte blocks of BG VRAM (water/lava tile animation)
    if (!hasPrevAnimSnapshot_ || (extractFrameIndex_ & 3u) == 0u) {
        uint32_t curHashes[2048];
        int tileDiffCount = 0;
        for (int t = 0; t < 2048; ++t) {
            uint32_t h = hash32ByteTile(mem.vram + static_cast<size_t>(t) * 32u);
            curHashes[t] = h;
            if (hasPrevAnimSnapshot_ && h != prevBgTileHash_[t]) {
                tileDiffCount++;
            }
        }
        if (hasPrevAnimSnapshot_ && tileDiffCount > 0 && tileDiffCount <= 160) {
            for (int t = 0; t < 2048; ++t) {
                if (curHashes[t] != prevBgTileHash_[t]) {
                    tileAnimHeat_[t] = static_cast<uint8_t>(std::min(24, static_cast<int>(tileAnimHeat_[t]) + 6));
                }
            }
        }
        std::memcpy(prevBgTileHash_, curHashes, sizeof(curHashes));
    }
    if ((extractFrameIndex_ % 44u) == 0u) {
        for (int t = 0; t < 2048; ++t) {
            if (tileAnimHeat_[t] > 0) tileAnimHeat_[t]--;
        }
    }
    hasPrevAnimSnapshot_ = true;
}

void GbaLayerExtractor::extract(
    const GbaPpuMemoryView& mem,
    const uint8_t* groundTruthRgba,
    uint32_t gtW,
    uint32_t gtH,
    Hd2dLayerFrame& outFrame
) {
    lastDiag_ = {};
    lastDiag_.ppuValid = mem.valid();

    auto markInvalid = [&]() {
        goodStreak_ = 0;
        badStreak_++;
        if (badStreak_ >= 5) {
            activeMultiLayer_ = false;
        }
        outFrame.useMultiLayer = activeMultiLayer_;
        if (!activeMultiLayer_) {
            outFrame.planeCount = 0;
        }
        outFrame.lightCount = 0;
        lastDiag_.multiLayerActive = outFrame.useMultiLayer;
        lastDiag_.planeCount = outFrame.planeCount;
        lastDiag_.activeLightCount = 0;
        lastDiag_.waterDetected = false;
    };

    if (!mem.valid() || !groundTruthRgba || gtW != kGbaW || gtH != kGbaH) {
        markInvalid();
        return;
    }

    updateTemporalAnimHeat(mem);

    uint16_t dispcnt = readU16(mem.io, 0x00);
    int bgMode = dispcnt & 0x7;
    lastDiag_.bgMode = bgMode;
    bool forcedBlank = (dispcnt & (1u << 7)) != 0;
    if (forcedBlank || bgMode >= 2) {
        markInvalid();
        return;
    }

    WindowConfig win = WindowConfig::fromIo(mem.io, dispcnt);

    bool objEnabled = (dispcnt & (1u << 12)) != 0;
    bool obj1D = (dispcnt & (1u << 6)) != 0;

    uint16_t bldcnt = readU16(mem.io, 0x50);
    uint16_t bldalpha = readU16(mem.io, 0x52);
    uint16_t bldy = readU16(mem.io, 0x54);
    int bldMode = (bldcnt >> 6) & 0x3;
    uint16_t firstTargetMask = bldcnt & 0x3Fu;
    uint16_t secondTargetMask = (bldcnt >> 8) & 0x3Fu;
    int eva = std::min(16, static_cast<int>(bldalpha & 0x1Fu));
    int evy = std::min(16, static_cast<int>(bldy & 0x1Fu));

    // Identify which OAM priorities actually contain at least one visible sprite
    bool oamPrioHasSprites[4] = {false, false, false, false};
    if (objEnabled) {
        for (int i = 0; i < 128; ++i) {
            size_t oamOff = static_cast<size_t>(i) * 8u;
            uint16_t attr0 = readU16(mem.oam, oamOff + 0);
            uint16_t attr2 = readU16(mem.oam, oamOff + 4);
            bool rotScale = (attr0 & 0x0100u) != 0;
            bool doubleOrDisable = (attr0 & 0x0200u) != 0;
            if (!rotScale && doubleOrDisable) continue;
            uint32_t objMode = (attr0 >> 10) & 0x3u;
            if (objMode == 2u || objMode == 3u) continue;
            uint32_t shape = (attr0 >> 14) & 0x3u;
            if (shape >= 3u) continue;
            oamPrioHasSprites[(attr2 >> 10) & 0x3u] = true;
        }
    }

    DrawBucket buckets[12];
    int bucketCount = 0;
    buckets[bucketCount++] = DrawBucket{DrawBucket::BACKDROP, -1, 3};

    for (int prio = 3; prio >= 0; --prio) {
        for (int bg = 3; bg >= 0; --bg) {
            if (bgMode == 1 && bg == 3) continue;
            if ((dispcnt & (1u << (8 + bg))) == 0) continue;
            uint16_t bgCnt = readU16(mem.io, static_cast<size_t>(0x08 + bg * 2));
            if (static_cast<int>(bgCnt & 0x3u) == prio) {
                buckets[bucketCount++] = DrawBucket{DrawBucket::BG, bg, prio};
                lastDiag_.activeBgCount++;
            }
        }
        if (oamPrioHasSprites[prio]) {
            buckets[bucketCount++] = DrawBucket{DrawBucket::OAM, -1, prio};
            lastDiag_.activeOamBuckets++;
        }
    }

    if (bucketCount <= 1) {
        markInvalid();
        return;
    }

    // Ensure plane and surface-mask buffers are allocated and zeroed
    for (int p = 0; p < Hd2dLayerFrame::kMaxPlanes; ++p) {
        if (outFrame.planes[p].size() != kLayerBytes) {
            outFrame.planes[p].assign(kLayerBytes, 0);
        } else {
            std::memset(outFrame.planes[p].data(), 0, kLayerBytes);
        }
        if (outFrame.surfaceMasks[p].size() != kLayerPixels) {
            outFrame.surfaceMasks[p].assign(kLayerPixels, 0);
        } else {
            std::memset(outFrame.surfaceMasks[p].data(), 0, kLayerPixels);
        }
    }

    // Helper to rasterize one bucket into target buffer (and optional mask / light candidates)
    auto rasterizeBucket = [&](
        const DrawBucket& b,
        uint8_t* dst,
        uint8_t* dstMask,
        std::vector<Hd2dPointLight>* lightOut,
        float planeZ,
        bool isHudPlane
    ) {
        if (b.kind == DrawBucket::BACKDROP) {
            renderBackdrop(mem, bldMode, firstTargetMask, evy, dst);
        } else if (b.kind == DrawBucket::BG) {
            if (bgMode == 1 && b.bgIndex == 2) {
                renderAffineBg2(mem, bldMode, firstTargetMask, secondTargetMask, eva, evy, win, dst);
            } else {
                renderTiledBg(mem, b.bgIndex, bldMode, firstTargetMask, secondTargetMask, eva, evy, win, dst,
                              dstMask, tileAnimHeat_, pramAnimHeat_);
            }
        } else {
            renderOamBucket(mem, b.prio, obj1D, bldMode, firstTargetMask, eva, evy, win, dst,
                            isHudPlane ? nullptr : lightOut, planeZ, true);
        }
    };

    // Detect if the frontmost bucket is a static HUD overlay (kept razor-sharp with minimal parallax shift)
    bool topIsHud = false;
    const int nonBackdropCount = bucketCount - 1;
    if (nonBackdropCount >= 2 && buckets[bucketCount - 1].kind == DrawBucket::BG && buckets[bucketCount - 1].prio == 0) {
        int topBg = buckets[bucketCount - 1].bgIndex;
        int topHofs = readU16(mem.io, static_cast<size_t>(0x10 + topBg * 4)) & 0x1FF;
        int topVofs = readU16(mem.io, static_cast<size_t>(0x12 + topBg * 4)) & 0x1FF;
        bool otherBgScrolled = false;
        for (int i = 1; i < bucketCount - 1; ++i) {
            if (buckets[i].kind == DrawBucket::BG) {
                int ob = buckets[i].bgIndex;
                int oh = readU16(mem.io, static_cast<size_t>(0x10 + ob * 4)) & 0x1FF;
                int ov = readU16(mem.io, static_cast<size_t>(0x12 + ob * 4)) & 0x1FF;
                if (oh != 0 || ov != 0) otherBgScrolled = true;
            }
        }
        if (hudProbeBuf_.size() != kLayerBytes) {
            hudProbeBuf_.assign(kLayerBytes, 0);
        } else {
            std::memset(hudProbeBuf_.data(), 0, kLayerBytes);
        }
        rasterizeBucket(buckets[bucketCount - 1], hudProbeBuf_.data(), nullptr, nullptr, 0.0f, true);
        bool edgeSparse = isHudOverlayPlane(hudProbeBuf_.data());
        topIsHud = edgeSparse || (topHofs == 0 && topVofs == 0 && otherBgScrolled);
    }

    // Assign buckets monotonically into 2..4 depth planes
    int planeOfBucket[12] = {};
    int planeCount = 0;

    if (nonBackdropCount == 1) {
        planeCount = 2;
        planeOfBucket[0] = 0;
        planeOfBucket[1] = 1;
        outFrame.planeZ[0] = -0.22f; outFrame.planeCocBias[0] = 0.55f; outFrame.planeIsHud[0] = false;
        outFrame.planeZ[1] =  0.00f; outFrame.planeCocBias[1] = 0.00f; outFrame.planeIsHud[1] = false;
    } else if (nonBackdropCount == 2) {
        planeCount = 2;
        planeOfBucket[0] = 0;
        planeOfBucket[1] = (buckets[1].kind == DrawBucket::BG) ? 0 : 1;
        planeOfBucket[2] = 1;
        if (planeOfBucket[1] == 0) {
            outFrame.planeZ[0] = -0.20f; outFrame.planeCocBias[0] = 0.45f; outFrame.planeIsHud[0] = false;
            outFrame.planeZ[1] =  0.00f; outFrame.planeCocBias[1] = 0.00f; outFrame.planeIsHud[1] = topIsHud;
        } else {
            // Backdrop + 2 OAM buckets or similar
            planeCount = 3;
            planeOfBucket[1] = 1;
            planeOfBucket[2] = 2;
            outFrame.planeZ[0] = -0.24f; outFrame.planeCocBias[0] = 0.72f; outFrame.planeIsHud[0] = false;
            outFrame.planeZ[1] = -0.06f; outFrame.planeCocBias[1] = 0.08f; outFrame.planeIsHud[1] = false;
            outFrame.planeZ[2] =  0.00f; outFrame.planeCocBias[2] = 0.00f; outFrame.planeIsHud[2] = topIsHud;
        }
    } else if (nonBackdropCount == 3) {
        planeCount = 3;
        planeOfBucket[0] = 0;
        bool mergeB1ToP0 = (buckets[1].kind == DrawBucket::BG);
        if (mergeB1ToP0) {
            planeOfBucket[1] = 0;
            planeOfBucket[2] = 1;
            planeOfBucket[3] = 2;
            outFrame.planeZ[0] = -0.26f; outFrame.planeCocBias[0] = 0.80f; outFrame.planeIsHud[0] = false;
            outFrame.planeZ[1] =  0.00f; outFrame.planeCocBias[1] = 0.00f; outFrame.planeIsHud[1] = false;
            if (topIsHud) {
                outFrame.planeZ[2] = 0.02f; outFrame.planeCocBias[2] = 0.00f; outFrame.planeIsHud[2] = true;
            } else if (buckets[3].kind == DrawBucket::OAM) {
                outFrame.planeZ[1] = -0.09f; outFrame.planeCocBias[1] = 0.22f; outFrame.planeIsHud[1] = false;
                outFrame.planeZ[2] =  0.00f; outFrame.planeCocBias[2] = 0.00f; outFrame.planeIsHud[2] = false;
            } else {
                outFrame.planeZ[2] = 0.13f; outFrame.planeCocBias[2] = 0.20f; outFrame.planeIsHud[2] = false;
            }
        } else {
            planeCount = 4;
            planeOfBucket[1] = 1;
            planeOfBucket[2] = 2;
            planeOfBucket[3] = 3;
            outFrame.planeZ[0] = -0.28f; outFrame.planeCocBias[0] = 0.82f; outFrame.planeIsHud[0] = false;
            outFrame.planeZ[1] = -0.11f; outFrame.planeCocBias[1] = 0.30f; outFrame.planeIsHud[1] = false;
            outFrame.planeZ[2] =  0.00f; outFrame.planeCocBias[2] = 0.00f; outFrame.planeIsHud[2] = false;
            outFrame.planeZ[3] = topIsHud ? 0.02f : 0.14f;
            outFrame.planeCocBias[3] = topIsHud ? 0.00f : 0.22f;
            outFrame.planeIsHud[3] = topIsHud;
        }
    } else {
        // nonBackdropCount >= 4 -> pack cleanly into 4 depth planes
        planeCount = 4;
        planeOfBucket[0] = 0;
        int remStart = 1;
        if (buckets[1].kind == DrawBucket::BG) {
            planeOfBucket[1] = 0;
            remStart = 2;
        }

        // Frontmost bucket: reserve Plane 3 if it's HUD or frontmost prio-0 canopy after sprites
        int lastOamIdx = -1;
        for (int i = remStart; i < bucketCount; ++i) {
            if (buckets[i].kind == DrawBucket::OAM) lastOamIdx = i;
        }

        int bodyEnd = bucketCount - 1;
        bool hasForegroundTop = topIsHud || (lastOamIdx >= remStart && lastOamIdx < bucketCount - 1);
        if (hasForegroundTop && (bucketCount - 1 - remStart) >= 2) {
            planeOfBucket[bucketCount - 1] = 3;
            bodyEnd = bucketCount - 2;
            outFrame.planeZ[3] = topIsHud ? 0.02f : 0.14f;
            outFrame.planeCocBias[3] = topIsHud ? 0.00f : 0.24f;
            outFrame.planeIsHud[3] = topIsHud;
        } else {
            // Put top bucket into focal Plane 2 if no separate foreground overlay
            planeCount = 3;
            outFrame.planeIsHud[3] = false;
        }

        int bodyCount = bodyEnd - remStart + 1;
        int focalSplit = (lastOamIdx >= remStart && lastOamIdx <= bodyEnd)
                             ? lastOamIdx
                             : (remStart + std::max(1, bodyCount / 2));
        if (focalSplit <= remStart && bodyCount >= 2) {
            focalSplit = remStart + 1;
        }

        for (int i = remStart; i <= bodyEnd; ++i) {
            if (i < focalSplit) {
                planeOfBucket[i] = 1;
            } else {
                planeOfBucket[i] = 2;
            }
        }

        outFrame.planeZ[0] = -0.28f; outFrame.planeCocBias[0] = 0.85f; outFrame.planeIsHud[0] = false;
        outFrame.planeZ[1] = -0.11f; outFrame.planeCocBias[1] = 0.34f; outFrame.planeIsHud[1] = false;
        outFrame.planeZ[2] =  0.00f; outFrame.planeCocBias[2] = 0.00f; outFrame.planeIsHud[2] = false;
    }

    // Render all buckets in strict back-to-front painter's order into their assigned plane
    std::vector<Hd2dPointLight> lightCandidates;
    lightCandidates.reserve(16);
    for (int i = 0; i < bucketCount; ++i) {
        int p = std::clamp(planeOfBucket[i], 0, planeCount - 1);
        if (i == bucketCount - 1 && topIsHud && !hudProbeBuf_.empty() &&
            buckets[i].kind == DrawBucket::BG && buckets[i].prio == 0) {
            uint8_t* dst = outFrame.planes[p].data();
            const uint8_t* src = hudProbeBuf_.data();
            for (size_t px = 0; px < kLayerBytes; px += 4) {
                compositePixelOver(dst + px, src[px + 0], src[px + 1], src[px + 2], src[px + 3]);
            }
            if (!outFrame.planeIsHud[p]) {
                // HUD plane won't act as water
                std::memset(outFrame.surfaceMasks[p].data(), 0, kLayerPixels);
            }
        } else {
            uint8_t* maskPtr = outFrame.planeIsHud[p] ? nullptr : outFrame.surfaceMasks[p].data();
            rasterizeBucket(buckets[i], outFrame.planes[p].data(), maskPtr, &lightCandidates,
                            outFrame.planeZ[p], outFrame.planeIsHud[p]);
        }
    }

    for (int p = 0; p < planeCount; ++p) {
        if (!outFrame.planeIsHud[p]) {
            padUnpopulatedOverscanEdges(outFrame.planes[p].data(), outFrame.surfaceMasks[p].data());
        } else {
            std::memset(outFrame.surfaceMasks[p].data(), 0, kLayerPixels);
        }
    }

    // Count core water pixels for diagnostics
    int waterPixelCount = 0;
    for (int p = 0; p < planeCount; ++p) {
        if (outFrame.planeIsHud[p]) continue;
        const uint8_t* mask = outFrame.surfaceMasks[p].data();
        for (int y = kMargin; y < kMargin + kGbaH; y += 2) {
            const uint8_t* row = mask + static_cast<size_t>(y) * kLayerW;
            for (int x = kMargin; x < kMargin + kGbaW; x += 2) {
                if (row[x] >= 128) waterPixelCount++;
            }
        }
    }

    // Append coarse BG emissive/window light pools and cluster + temporally smooth top K lights
    extractBgLightCandidates(outFrame, planeCount, lightCandidates);
    std::vector<Hd2dPointLight> clustered;
    clustered.reserve(Hd2dLayerFrame::kMaxLights);
    std::sort(lightCandidates.begin(), lightCandidates.end(),
              [](const Hd2dPointLight& a, const Hd2dPointLight& b) { return a.intensity > b.intensity; });
    for (const auto& c : lightCandidates) {
        bool merged = false;
        for (auto& existing : clustered) {
            float dx = c.x - existing.x;
            float dy = c.y - existing.y;
            if ((dx * dx + dy * dy) <= (0.11f * 0.11f)) {
                existing.radius = std::max(existing.radius, c.radius);
                existing.intensity = std::min(1.1f, existing.intensity + c.intensity * 0.25f);
                merged = true;
                break;
            }
        }
        if (!merged && static_cast<int>(clustered.size()) < Hd2dLayerFrame::kMaxLights) {
            clustered.push_back(c);
        }
    }

    bool matchedSlot[Hd2dLayerFrame::kMaxLights] = {};
    for (const auto& c : clustered) {
        int bestIdx = -1;
        float bestDist2 = 0.16f * 0.16f;
        for (int k = 0; k < Hd2dLayerFrame::kMaxLights; ++k) {
            if (matchedSlot[k] || trackedLightLife_[k] <= 0.01f) continue;
            float dx = c.x - trackedLights_[k].x;
            float dy = c.y - trackedLights_[k].y;
            float d2 = dx * dx + dy * dy;
            if (d2 < bestDist2) {
                bestDist2 = d2;
                bestIdx = k;
            }
        }
        if (bestIdx >= 0) {
            matchedSlot[bestIdx] = true;
            auto& t = trackedLights_[bestIdx];
            t.x += (c.x - t.x) * 0.35f;
            t.y += (c.y - t.y) * 0.35f;
            t.z += (c.z - t.z) * 0.30f;
            t.radius += (c.radius - t.radius) * 0.30f;
            t.r += (c.r - t.r) * 0.28f;
            t.g += (c.g - t.g) * 0.28f;
            t.b += (c.b - t.b) * 0.28f;
            t.intensity += (c.intensity - t.intensity) * 0.26f;
            trackedLightLife_[bestIdx] = std::min(1.0f, trackedLightLife_[bestIdx] + 0.22f);
        } else {
            int freeIdx = -1;
            float minLife = 2.0f;
            for (int k = 0; k < Hd2dLayerFrame::kMaxLights; ++k) {
                if (!matchedSlot[k] && trackedLightLife_[k] < minLife) {
                    minLife = trackedLightLife_[k];
                    freeIdx = k;
                }
            }
            if (freeIdx >= 0) {
                matchedSlot[freeIdx] = true;
                trackedLights_[freeIdx] = c;
                trackedLightLife_[freeIdx] = 0.22f;
            }
        }
    }

    int outLights = 0;
    for (int k = 0; k < Hd2dLayerFrame::kMaxLights; ++k) {
        if (!matchedSlot[k] && trackedLightLife_[k] > 0.0f) {
            trackedLightLife_[k] = std::max(0.0f, trackedLightLife_[k] - 0.14f);
        }
        if (trackedLightLife_[k] > 0.04f && outLights < Hd2dLayerFrame::kMaxLights) {
            Hd2dPointLight outPt = trackedLights_[k];
            outPt.intensity *= trackedLightLife_[k];
            outFrame.lights[outLights++] = outPt;
        }
    }
    outFrame.lightCount = outLights;
    lastDiag_.activeLightCount = outLights;
    lastDiag_.waterDetected = (waterPixelCount >= 8); // sampled 2x2 step (8 samples == >=32 water pixels)

    outFrame.planeCount = planeCount;
    float avgErr = 0.0f;
    float matchRatio = 0.0f;
    bool verified = verifyAgainstGroundTruth(outFrame, groundTruthRgba, gtW, gtH, avgErr, matchRatio);
    const bool stayValid = (planeCount >= 2 && avgErr <= 48.0f && matchRatio >= 0.58f);
    if (verified) {
        badStreak_ = 0;
        goodStreak_++;
        if (goodStreak_ >= 2 || matchRatio >= 0.86f) {
            activeMultiLayer_ = true;
        }
    } else if (activeMultiLayer_ && stayValid) {
        // Hold multi-layer steady across brief translucent/HUD/scroll frames without strobing
        badStreak_ = 0;
    } else {
        goodStreak_ = 0;
        badStreak_++;
        if (badStreak_ >= 10) {
            activeMultiLayer_ = false;
        }
    }
    outFrame.useMultiLayer = activeMultiLayer_ && planeCount >= 2;
    lastDiag_.planeCount = planeCount;
    lastDiag_.avgError = avgErr;
    lastDiag_.matchRatio = matchRatio;
    lastDiag_.multiLayerActive = outFrame.useMultiLayer;
}

bool GbaLayerExtractor::verifyAgainstGroundTruth(
    const Hd2dLayerFrame& frame,
    const uint8_t* groundTruthRgba,
    uint32_t gtW,
    uint32_t gtH,
    float& outAvgErr,
    float& outMatchRatio
) const {
    outAvgErr = 255.0f;
    outMatchRatio = 0.0f;
    if (!groundTruthRgba || gtW != kGbaW || gtH != kGbaH || frame.planeCount < 2) {
        return false;
    }

    uint64_t totalAbsDiff = 0;
    uint32_t matched = 0;
    constexpr int kCols = 16;
    constexpr int kRows = 10;
    constexpr int kTotal = kCols * kRows; // 160

    for (int j = 0; j < kRows; ++j) {
        int y = 8 + j * 16;
        int ly = y + kMargin;
        for (int i = 0; i < kCols; ++i) {
            int x = 7 + i * 15;
            int lx = x + kMargin;
            size_t layerPx = (static_cast<size_t>(ly) * kLayerW + lx) * 4u;

            uint8_t acc[4] = {0, 0, 0, 0};
            for (int p = 0; p < frame.planeCount; ++p) {
                const uint8_t* sp = frame.planes[p].data() + layerPx;
                compositePixelOver(acc, sp[0], sp[1], sp[2], sp[3]);
            }

            const uint8_t* gt = groundTruthRgba + (static_cast<size_t>(y) * kGbaW + x) * 4u;
            int dr = std::abs(static_cast<int>(acc[0]) - static_cast<int>(gt[0]));
            int dg = std::abs(static_cast<int>(acc[1]) - static_cast<int>(gt[1]));
            int db = std::abs(static_cast<int>(acc[2]) - static_cast<int>(gt[2]));
            totalAbsDiff += static_cast<uint64_t>(dr + dg + db);
            if (std::max({dr, dg, db}) <= 52) {
                matched++;
            }
        }
    }

    outAvgErr = static_cast<float>(totalAbsDiff) / static_cast<float>(kTotal * 3);
    outMatchRatio = static_cast<float>(matched) / static_cast<float>(kTotal);
    return outAvgErr <= 36.0f && outMatchRatio >= 0.72f;
}
