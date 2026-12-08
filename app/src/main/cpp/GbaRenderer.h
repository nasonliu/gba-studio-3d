#pragma once

#include "GbaLayerExtractor.h"

#include <GLES3/gl3.h>
#include <android/asset_manager.h>
#include <array>
#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

struct Hd2dRenderConfig {
    bool enabled = false;
    float parallaxStrength = 0.65f;
    float blurStrength = 0.42f;
    float bloomStrength = 0.42f;
    float lightStrength = 0.50f;
    float dioramaTilt = 0.22f;
    float dynamicLightStrength = 0.72f;
    float waterFxStrength = 0.75f;
};

class GbaRenderer {
public:
    GbaRenderer();
    ~GbaRenderer();

    void setAssetManager(AAssetManager* mgr);
    void onSurfaceCreated();
    void onSurfaceChanged(int width, int height);
    void onSurfaceDestroyed();

    void setShaderConfig(int shaderId, int colorCorrection, float interframeBlend);
    void setBezelStyle(int bezelStyle);
    void setCustomBezelRgba(const uint8_t* rgba, int width, int height);
    void setHd2dConfig(const Hd2dRenderConfig& config);
    void setHd2dCamera(float yaw, float pitch);
    bool isHd2dPipelineReady() const { return hd2dPipelineReady_.load(std::memory_order_relaxed); }

    void renderFrame(
        const uint8_t* rgba,
        uint32_t srcW,
        uint32_t srcH,
        uint64_t frameId,
        const float ambient4x3[12],
        const Hd2dLayerFrame* hd2dLayers,
        uint64_t hd2dFrameId,
        int viewX,
        int viewY,
        int viewW,
        int viewH,
        int surfaceW,
        int surfaceH
    );

private:
    std::string loadAssetText(const char* path);
    GLuint compileShader(GLenum type, const char* src, const char* name);
    GLuint linkProgramFromSrc(const char* vertSrc, const char* vertName, const char* fragPath);
    GLuint linkProgram(const char* vertSrc, const char* fragPath);
    void ensureFbo(uint32_t w, uint32_t h);
    void ensureHd2dFbos(uint32_t sceneW, uint32_t sceneH);
    void renderHd2dPipeline(
        bool usePreprocess,
        const Hd2dLayerFrame* hd2dLayers,
        uint64_t hd2dFrameId,
        const Hd2dRenderConfig& cfg,
        float camYaw,
        float camPitch,
        int viewX,
        int viewY,
        int viewW,
        int viewH
    );
    void releaseGlResources();

    AAssetManager* assetManager_ = nullptr;
    bool glReady_ = false;
    int surfaceW_ = 1280;
    int surfaceH_ = 720;

    GLuint vao_ = 0;
    GLuint fboQuadVbo_ = 0;
    GLuint screenQuadVbo_ = 0;
    GLuint hd2dLayerQuadVbo_ = 0;
    GLuint hd2dSingleQuadVbo_ = 0;

    GLuint rawTex_ = 0;
    GLuint prevTex_ = 0;
    GLuint processedTex_ = 0;
    GLuint processedFbo_ = 0;
    uint32_t fboW_ = 0;
    uint32_t fboH_ = 0;

    // HD-2D GL resources
    std::array<GLuint, Hd2dLayerFrame::kMaxPlanes> layerTex_{};
    std::array<GLuint, Hd2dLayerFrame::kMaxPlanes> layerMaskTex_{};
    GLuint fallbackMaskTex_ = 0;
    GLuint hd2dSceneTex_ = 0;
    GLuint hd2dMetaTex_ = 0;
    GLuint hd2dSceneFbo_ = 0;
    uint32_t hd2dSceneW_ = 0;
    uint32_t hd2dSceneH_ = 0;
    std::array<GLuint, 2> bloomTex_{};
    std::array<GLuint, 2> bloomFbo_{};
    bool bloomAllocated_ = false;

    GLuint preprocessProg_ = 0;
    GLuint bezelProg_ = 0;
    GLuint hd2dPlaneProg_ = 0;
    GLuint hd2dBloomProg_ = 0;
    GLuint hd2dCompositeProg_ = 0;
    std::atomic<bool> hd2dPipelineReady_{false};
    std::array<GLuint, 12> filterProgs_{};

    GLuint customBezelTex_ = 0;
    bool hasCustomBezelTex_ = false;
    std::mutex customBezelMutex_;
    std::vector<uint8_t> pendingCustomBezel_;
    int pendingBezelW_ = 0;
    int pendingBezelH_ = 0;
    bool customBezelDirty_ = false;

    std::mutex hd2dMutex_;
    Hd2dRenderConfig hd2dConfig_{};
    float camYaw_ = 0.0f;
    float camPitch_ = 0.0f;
    uint64_t lastUploadedHd2dFrameId_ = 0;

    int shaderId_ = 1;           // Default: LCD-Grid v2
    int colorCorrection_ = 2;    // Default: AGS-101 vivid correction
    float interframeBlend_ = 0.25f;
    int bezelStyle_ = 1;         // Default: GBA Classic Indigo

    uint64_t lastUploadedFrameId_ = 0;
    float timeSec_ = 0.0f;
    float smoothAmbient_[12] = {};
};
