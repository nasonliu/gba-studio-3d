#include "GbaRenderer.h"
#include <android/log.h>
#include <algorithm>
#include <cmath>
#include <cstring>

#define LOG_TAG "GbaRenderer"
#define ALOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define ALOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static constexpr const char* kFilterFragPaths[12] = {
    "shaders/filter_raw.frag",
    "shaders/filter_lcd_grid_v2.frag",
    "shaders/filter_lcd3x.frag",
    "shaders/filter_ags101.frag",
    "shaders/filter_agb001.frag",
    "shaders/filter_dot_matrix.frag",
    "shaders/filter_crt_lottes.frag",
    "shaders/filter_crt_geom.frag",
    "shaders/filter_crt_easymode.frag",
    "shaders/filter_sharp_bilinear.frag",
    "shaders/filter_xbr_lite.frag",
    "shaders/filter_lcd4x_kpa.frag",
};

namespace {

void mulMat4(float out[16], const float a[16], const float b[16]) {
    for (int col = 0; col < 4; ++col) {
        for (int row = 0; row < 4; ++row) {
            out[col * 4 + row] =
                a[0 * 4 + row] * b[col * 4 + 0] +
                a[1 * 4 + row] * b[col * 4 + 1] +
                a[2 * 4 + row] * b[col * 4 + 2] +
                a[3 * 4 + row] * b[col * 4 + 3];
        }
    }
}

void buildHd2dPlaneMvp(
    float outMvp[16],
    float planeZ,
    float yawRad,
    float pitchRad,
    float safetyZoom
) {
    // Symmetric perspective projection matching 3:2 GBA viewport at neutral camera distance
    constexpr float kTanHalfFovY = 0.32491970f; // tan(18 deg)
    constexpr float kCamDist = 1.0f / kTanHalfFovY;
    constexpr float kAspect = 1.5f;
    constexpr float kNear = 0.4f;
    constexpr float kFar = 20.0f;

    float proj[16] = {};
    proj[0] = kCamDist / kAspect;
    proj[5] = kCamDist;
    proj[10] = -(kFar + kNear) / (kFar - kNear);
    proj[11] = -1.0f;
    proj[14] = -(2.0f * kFar * kNear) / (kFar - kNear);

    float cosP = std::cos(pitchRad);
    float sinP = std::sin(pitchRad);
    float cosY = std::cos(yawRad);
    float sinY = std::sin(yawRad);

    float eyeX = kCamDist * sinY * cosP;
    float eyeY = kCamDist * sinP;
    float eyeZ = kCamDist * cosY * cosP;

    float fx = -eyeX / kCamDist;
    float fy = -eyeY / kCamDist;
    float fz = -eyeZ / kCamDist;

    // right = normalize(cross(forward, (0, 1, 0)))
    float rx = -fz;
    float ry = 0.0f;
    float rz = fx;
    float rLen = std::hypot(rx, rz);
    if (rLen > 1e-5f) {
        rx /= rLen;
        rz /= rLen;
    } else {
        rx = 1.0f;
        rz = 0.0f;
    }

    // up = cross(right, forward)
    float ux = ry * fz - rz * fy;
    float uy = rz * fx - rx * fz;
    float uz = rx * fy - ry * fx;

    float view[16] = {};
    view[0] = rx;   view[4] = ry;   view[8]  = rz;   view[12] = -(rx * eyeX + ry * eyeY + rz * eyeZ);
    view[1] = ux;   view[5] = uy;   view[9]  = uz;   view[13] = -(ux * eyeX + uy * eyeY + uz * eyeZ);
    view[2] = -fx;  view[6] = -fy;  view[10] = -fz;  view[14] =  (fx * eyeX + fy * eyeY + fz * eyeZ);
    view[15] = 1.0f;

    // Perspective scale compensation so all Z planes match 1:1 pixel coordinates at neutral rest
    float scale = ((kCamDist - planeZ) / kCamDist) * safetyZoom;
    float model[16] = {};
    model[0] = scale;
    model[5] = scale;
    model[10] = 1.0f;
    model[14] = planeZ;
    model[15] = 1.0f;

    float pv[16];
    mulMat4(pv, proj, view);
    mulMat4(outMvp, pv, model);
}

void bindQuadAttribs(GLuint vbo) {
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));
}

} // namespace

GbaRenderer::GbaRenderer() {
    filterProgs_.fill(0);
    layerTex_.fill(0);
    layerMaskTex_.fill(0);
    fallbackMaskTex_ = 0;
    bloomTex_.fill(0);
    bloomFbo_.fill(0);
}

GbaRenderer::~GbaRenderer() {
    releaseGlResources();
}

void GbaRenderer::setAssetManager(AAssetManager* mgr) {
    assetManager_ = mgr;
}

void GbaRenderer::setShaderConfig(int shaderId, int colorCorrection, float interframeBlend) {
    shaderId_ = std::clamp(shaderId, 0, 11);
    colorCorrection_ = std::clamp(colorCorrection, 0, 2);
    interframeBlend_ = std::clamp(interframeBlend, 0.0f, 0.65f);
}

void GbaRenderer::setBezelStyle(int bezelStyle) {
    bezelStyle_ = std::clamp(bezelStyle, 0, 14);
}

void GbaRenderer::setCustomBezelRgba(const uint8_t* rgba, int width, int height) {
    std::lock_guard<std::mutex> lock(customBezelMutex_);
    if (!rgba || width <= 0 || height <= 0) {
        pendingCustomBezel_.clear();
        pendingBezelW_ = 0;
        pendingBezelH_ = 0;
        customBezelDirty_ = true;
        return;
    }
    const size_t bytes = static_cast<size_t>(width) * height * 4;
    pendingCustomBezel_.assign(rgba, rgba + bytes);
    pendingBezelW_ = width;
    pendingBezelH_ = height;
    customBezelDirty_ = true;
}

void GbaRenderer::setHd2dConfig(const Hd2dRenderConfig& config) {
    std::lock_guard<std::mutex> lock(hd2dMutex_);
    hd2dConfig_ = config;
    hd2dConfig_.parallaxStrength = std::clamp(config.parallaxStrength, 0.0f, 1.0f);
    hd2dConfig_.blurStrength = std::clamp(config.blurStrength, 0.0f, 1.0f);
    hd2dConfig_.bloomStrength = std::clamp(config.bloomStrength, 0.0f, 1.0f);
    hd2dConfig_.lightStrength = std::clamp(config.lightStrength, 0.0f, 1.0f);
    hd2dConfig_.dioramaTilt = std::clamp(config.dioramaTilt, 0.0f, 1.0f);
}

void GbaRenderer::setHd2dCamera(float yaw, float pitch) {
    std::lock_guard<std::mutex> lock(hd2dMutex_);
    camYaw_ = std::clamp(yaw, -1.0f, 1.0f);
    camPitch_ = std::clamp(pitch, -1.0f, 1.0f);
}

std::string GbaRenderer::loadAssetText(const char* path) {
    if (!assetManager_) return "";
    AAsset* asset = AAssetManager_open(assetManager_, path, AASSET_MODE_BUFFER);
    if (!asset) {
        ALOGE("Failed to open asset: %s", path);
        return "";
    }
    off_t len = AAsset_getLength(asset);
    std::string out(static_cast<size_t>(len), '\0');
    AAsset_read(asset, out.data(), static_cast<size_t>(len));
    AAsset_close(asset);
    return out;
}

GLuint GbaRenderer::compileShader(GLenum type, const char* src, const char* name) {
    GLuint shader = glCreateShader(type);
    glShaderSource(shader, 1, &src, nullptr);
    glCompileShader(shader);
    GLint compiled = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (!compiled) {
        char log[1024];
        glGetShaderInfoLog(shader, sizeof(log), nullptr, log);
        ALOGE("Shader compile failed (%s): %s", name, log);
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

GLuint GbaRenderer::linkProgramFromSrc(const char* vertSrc, const char* vertName, const char* fragPath) {
    std::string fragSrc = loadAssetText(fragPath);
    if (fragSrc.empty()) return 0;

    GLuint vs = compileShader(GL_VERTEX_SHADER, vertSrc, vertName);
    GLuint fs = compileShader(GL_FRAGMENT_SHADER, fragSrc.c_str(), fragPath);
    if (!vs || !fs) {
        if (vs) glDeleteShader(vs);
        if (fs) glDeleteShader(fs);
        return 0;
    }

    GLuint prog = glCreateProgram();
    glAttachShader(prog, vs);
    glAttachShader(prog, fs);
    glLinkProgram(prog);
    glDeleteShader(vs);
    glDeleteShader(fs);

    GLint linked = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &linked);
    if (!linked) {
        char log[1024];
        glGetProgramInfoLog(prog, sizeof(log), nullptr, log);
        ALOGE("Program link failed (%s): %s", fragPath, log);
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

GLuint GbaRenderer::linkProgram(const char* vertSrc, const char* fragPath) {
    return linkProgramFromSrc(vertSrc, "quad.vert", fragPath);
}

void GbaRenderer::releaseGlResources() {
    if (!glReady_) return;
    if (vao_) glDeleteVertexArrays(1, &vao_);
    if (fboQuadVbo_) glDeleteBuffers(1, &fboQuadVbo_);
    if (screenQuadVbo_) glDeleteBuffers(1, &screenQuadVbo_);
    if (hd2dLayerQuadVbo_) glDeleteBuffers(1, &hd2dLayerQuadVbo_);
    if (hd2dSingleQuadVbo_) glDeleteBuffers(1, &hd2dSingleQuadVbo_);

    if (rawTex_) glDeleteTextures(1, &rawTex_);
    if (prevTex_) glDeleteTextures(1, &prevTex_);
    if (processedTex_) glDeleteTextures(1, &processedTex_);
    if (customBezelTex_) glDeleteTextures(1, &customBezelTex_);
    for (auto& t : layerTex_) {
        if (t) glDeleteTextures(1, &t);
        t = 0;
    }
    for (auto& t : layerMaskTex_) {
        if (t) glDeleteTextures(1, &t);
        t = 0;
    }
    if (fallbackMaskTex_) {
        glDeleteTextures(1, &fallbackMaskTex_);
        fallbackMaskTex_ = 0;
    }
    if (hd2dSceneTex_) glDeleteTextures(1, &hd2dSceneTex_);
    if (hd2dMetaTex_) glDeleteTextures(1, &hd2dMetaTex_);
    for (auto& t : bloomTex_) {
        if (t) glDeleteTextures(1, &t);
        t = 0;
    }

    if (processedFbo_) glDeleteFramebuffers(1, &processedFbo_);
    if (hd2dSceneFbo_) glDeleteFramebuffers(1, &hd2dSceneFbo_);
    for (auto& f : bloomFbo_) {
        if (f) glDeleteFramebuffers(1, &f);
        f = 0;
    }

    if (preprocessProg_) glDeleteProgram(preprocessProg_);
    if (bezelProg_) glDeleteProgram(bezelProg_);
    if (hd2dPlaneProg_) glDeleteProgram(hd2dPlaneProg_);
    if (hd2dBloomProg_) glDeleteProgram(hd2dBloomProg_);
    if (hd2dCompositeProg_) glDeleteProgram(hd2dCompositeProg_);
    for (auto& p : filterProgs_) {
        if (p) glDeleteProgram(p);
        p = 0;
    }

    vao_ = fboQuadVbo_ = screenQuadVbo_ = hd2dLayerQuadVbo_ = hd2dSingleQuadVbo_ = 0;
    rawTex_ = prevTex_ = processedTex_ = customBezelTex_ = processedFbo_ = 0;
    hd2dSceneTex_ = hd2dMetaTex_ = hd2dSceneFbo_ = 0;
    hd2dSceneW_ = hd2dSceneH_ = 0;
    bloomAllocated_ = false;
    preprocessProg_ = bezelProg_ = hd2dPlaneProg_ = hd2dBloomProg_ = hd2dCompositeProg_ = 0;
    hd2dPipelineReady_.store(false, std::memory_order_relaxed);
    fboW_ = fboH_ = 0;
    hasCustomBezelTex_ = false;
    glReady_ = false;
}

void GbaRenderer::onSurfaceDestroyed() {
    releaseGlResources();
}

void GbaRenderer::onSurfaceCreated() {
    // Old EGL context may already be destroyed on Android pause/resume; zero handles without glDelete*.
    vao_ = fboQuadVbo_ = screenQuadVbo_ = hd2dLayerQuadVbo_ = hd2dSingleQuadVbo_ = 0;
    rawTex_ = prevTex_ = processedTex_ = customBezelTex_ = processedFbo_ = 0;
    hd2dSceneTex_ = hd2dMetaTex_ = hd2dSceneFbo_ = 0;
    hd2dSceneW_ = hd2dSceneH_ = 0;
    bloomAllocated_ = false;
    layerTex_.fill(0);
    layerMaskTex_.fill(0);
    fallbackMaskTex_ = 0;
    bloomTex_.fill(0);
    bloomFbo_.fill(0);
    preprocessProg_ = bezelProg_ = hd2dPlaneProg_ = hd2dBloomProg_ = hd2dCompositeProg_ = 0;
    hd2dPipelineReady_.store(false, std::memory_order_relaxed);
    filterProgs_.fill(0);
    fboW_ = fboH_ = 0;
    lastUploadedHd2dFrameId_ = 0;
    hasCustomBezelTex_ = false;
    glReady_ = false;

    std::string vertSrc = loadAssetText("shaders/quad.vert");
    if (vertSrc.empty()) {
        ALOGE("Missing shaders/quad.vert!");
        return;
    }

    preprocessProg_ = linkProgram(vertSrc.c_str(), "shaders/preprocess.frag");
    bezelProg_ = linkProgram(vertSrc.c_str(), "shaders/bezel_overlay.frag");
    for (size_t i = 0; i < filterProgs_.size(); ++i) {
        filterProgs_[i] = linkProgram(vertSrc.c_str(), kFilterFragPaths[i]);
    }

    std::string hd2dVertSrc = loadAssetText("shaders/hd2d_plane.vert");
    if (!hd2dVertSrc.empty()) {
        hd2dPlaneProg_ = linkProgramFromSrc(hd2dVertSrc.c_str(), "hd2d_plane.vert", "shaders/hd2d_plane.frag");
    }
    hd2dBloomProg_ = linkProgram(vertSrc.c_str(), "shaders/hd2d_bloom.frag");
    hd2dCompositeProg_ = linkProgram(vertSrc.c_str(), "shaders/hd2d_composite.frag");

    glGenVertexArrays(1, &vao_);
    glBindVertexArray(vao_);

    // Pass 1 & HD-2D post-process FBO quads: non-flipped UVs (bottom=-1 -> v=0, top=+1 -> v=1)
    static const float kFboQuad[] = {
        -1.0f, -1.0f, 0.0f, 0.0f,
         1.0f, -1.0f, 1.0f, 0.0f,
        -1.0f,  1.0f, 0.0f, 1.0f,
         1.0f,  1.0f, 1.0f, 1.0f,
    };
    glGenBuffers(1, &fboQuadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, fboQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(kFboQuad), kFboQuad, GL_STATIC_DRAW);

    // Classic 2D screen pass: top (+1) maps to CPU row 0 (v=0), bottom (-1) maps to v=1
    static const float kScreenQuad[] = {
        -1.0f, -1.0f, 0.0f, 1.0f,
         1.0f, -1.0f, 1.0f, 1.0f,
        -1.0f,  1.0f, 0.0f, 0.0f,
         1.0f,  1.0f, 1.0f, 0.0f,
    };
    glGenBuffers(1, &screenQuadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, screenQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(kScreenQuad), kScreenQuad, GL_STATIC_DRAW);

    // HD-2D 288x208 overscanned world-space plane quad: [-1.8, +1.8] x [-1.3, +1.3]
    static const float kHd2dLayerQuad[] = {
        -1.8f, -1.3f, 0.0f, 1.0f,
         1.8f, -1.3f, 1.0f, 1.0f,
        -1.8f,  1.3f, 0.0f, 0.0f,
         1.8f,  1.3f, 1.0f, 0.0f,
    };
    glGenBuffers(1, &hd2dLayerQuadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, hd2dLayerQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(kHd2dLayerQuad), kHd2dLayerQuad, GL_STATIC_DRAW);

    // HD-2D 240x160 single-plane fallback world-space quad: [-1.5, +1.5] x [-1.0, +1.0]
    static const float kHd2dSingleQuad[] = {
        -1.5f, -1.0f, 0.0f, 1.0f,
         1.5f, -1.0f, 1.0f, 1.0f,
        -1.5f,  1.0f, 0.0f, 0.0f,
         1.5f,  1.0f, 1.0f, 0.0f,
    };
    glGenBuffers(1, &hd2dSingleQuadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, hd2dSingleQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(kHd2dSingleQuad), kHd2dSingleQuad, GL_STATIC_DRAW);

    auto makeTex = [](GLint filter) -> GLuint {
        GLuint t = 0;
        glGenTextures(1, &t);
        glBindTexture(GL_TEXTURE_2D, t);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        return t;
    };

    rawTex_ = makeTex(GL_NEAREST);
    prevTex_ = makeTex(GL_NEAREST);
    processedTex_ = makeTex(GL_NEAREST);
    glGenFramebuffers(1, &processedFbo_);

    std::vector<uint8_t> emptyLayer(static_cast<size_t>(Hd2dLayerFrame::kWidth) * Hd2dLayerFrame::kHeight * 4, 0);
    std::vector<uint8_t> emptyMask(static_cast<size_t>(Hd2dLayerFrame::kWidth) * Hd2dLayerFrame::kHeight, 0);
    for (int i = 0; i < Hd2dLayerFrame::kMaxPlanes; ++i) {
        layerTex_[i] = makeTex(GL_NEAREST);
        glBindTexture(GL_TEXTURE_2D, layerTex_[i]);
        glTexImage2D(
            GL_TEXTURE_2D, 0, GL_RGBA8,
            Hd2dLayerFrame::kWidth, Hd2dLayerFrame::kHeight,
            0, GL_RGBA, GL_UNSIGNED_BYTE, emptyLayer.data()
        );

        layerMaskTex_[i] = makeTex(GL_NEAREST);
        glBindTexture(GL_TEXTURE_2D, layerMaskTex_[i]);
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
        glTexImage2D(
            GL_TEXTURE_2D, 0, GL_R8,
            Hd2dLayerFrame::kWidth, Hd2dLayerFrame::kHeight,
            0, GL_RED, GL_UNSIGNED_BYTE, emptyMask.data()
        );
    }
    fallbackMaskTex_ = makeTex(GL_NEAREST);
    glBindTexture(GL_TEXTURE_2D, fallbackMaskTex_);
    uint8_t zeroMask = 0;
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, 1, 1, 0, GL_RED, GL_UNSIGNED_BYTE, &zeroMask);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 4);

    hd2dSceneTex_ = makeTex(GL_LINEAR);
    hd2dMetaTex_ = makeTex(GL_LINEAR);
    glGenFramebuffers(1, &hd2dSceneFbo_);

    bloomTex_[0] = makeTex(GL_LINEAR);
    bloomTex_[1] = makeTex(GL_LINEAR);
    glGenFramebuffers(2, bloomFbo_.data());

    lastUploadedFrameId_ = 0;
    glReady_ = true;
    const bool hd2dReady = (hd2dPlaneProg_ != 0 && hd2dBloomProg_ != 0 && hd2dCompositeProg_ != 0);
    hd2dPipelineReady_.store(hd2dReady, std::memory_order_relaxed);
    ALOGI("GbaRenderer GLES 3.0 + HD-2D pipeline initialized (hd2dReady=%d).", hd2dReady ? 1 : 0);
}

void GbaRenderer::onSurfaceChanged(int width, int height) {
    surfaceW_ = std::max(1, width);
    surfaceH_ = std::max(1, height);
}

void GbaRenderer::ensureFbo(uint32_t w, uint32_t h) {
    if (fboW_ == w && fboH_ == h) return;
    fboW_ = w;
    fboH_ = h;
    std::vector<uint8_t> zeros(w * h * 4, 0);

    glBindTexture(GL_TEXTURE_2D, rawTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, zeros.data());

    glBindTexture(GL_TEXTURE_2D, prevTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, zeros.data());

    glBindTexture(GL_TEXTURE_2D, processedTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, zeros.data());

    glBindFramebuffer(GL_FRAMEBUFFER, processedFbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, processedTex_, 0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
}

void GbaRenderer::ensureHd2dFbos(uint32_t sceneW, uint32_t sceneH) {
    if (!bloomAllocated_) {
        bloomAllocated_ = true;
        std::vector<uint8_t> zeros(240 * 160 * 4, 0);
        for (int i = 0; i < 2; ++i) {
            glBindTexture(GL_TEXTURE_2D, bloomTex_[i]);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 240, 160, 0, GL_RGBA, GL_UNSIGNED_BYTE, zeros.data());
            glBindFramebuffer(GL_FRAMEBUFFER, bloomFbo_[i]);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, bloomTex_[i], 0);
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
    }

    if (hd2dSceneW_ == sceneW && hd2dSceneH_ == sceneH) return;
    hd2dSceneW_ = sceneW;
    hd2dSceneH_ = sceneH;
    std::vector<uint8_t> zeros(static_cast<size_t>(sceneW) * sceneH * 4, 0);

    glBindTexture(GL_TEXTURE_2D, hd2dSceneTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, sceneW, sceneH, 0, GL_RGBA, GL_UNSIGNED_BYTE, zeros.data());

    glBindTexture(GL_TEXTURE_2D, hd2dMetaTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, sceneW, sceneH, 0, GL_RGBA, GL_UNSIGNED_BYTE, zeros.data());

    glBindFramebuffer(GL_FRAMEBUFFER, hd2dSceneFbo_);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, hd2dSceneTex_, 0);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT1, GL_TEXTURE_2D, hd2dMetaTex_, 0);
    static constexpr GLenum kMrtAttachments[2] = {GL_COLOR_ATTACHMENT0, GL_COLOR_ATTACHMENT1};
    glDrawBuffers(2, kMrtAttachments);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
}

void GbaRenderer::renderHd2dPipeline(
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
) {
    const uint32_t sceneW = static_cast<uint32_t>(std::clamp(viewW, 240, 960));
    const uint32_t sceneH = static_cast<uint32_t>(std::clamp(viewH, 160, 640));
    ensureHd2dFbos(sceneW, sceneH);

    const bool multiLayer = (hd2dLayers != nullptr && hd2dLayers->useMultiLayer && hd2dLayers->planeCount >= 2);
    if (multiLayer && hd2dFrameId != lastUploadedHd2dFrameId_) {
        int count = std::min(hd2dLayers->planeCount, Hd2dLayerFrame::kMaxPlanes);
        for (int p = 0; p < count; ++p) {
            if (!hd2dLayers->planes[p].empty()) {
                glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
                glBindTexture(GL_TEXTURE_2D, layerTex_[p]);
                glTexSubImage2D(
                    GL_TEXTURE_2D, 0, 0, 0,
                    Hd2dLayerFrame::kWidth, Hd2dLayerFrame::kHeight,
                    GL_RGBA, GL_UNSIGNED_BYTE, hd2dLayers->planes[p].data()
                );
            }
            if (!hd2dLayers->surfaceMasks[p].empty()) {
                glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
                glBindTexture(GL_TEXTURE_2D, layerMaskTex_[p]);
                glTexSubImage2D(
                    GL_TEXTURE_2D, 0, 0, 0,
                    Hd2dLayerFrame::kWidth, Hd2dLayerFrame::kHeight,
                    GL_RED, GL_UNSIGNED_BYTE, hd2dLayers->surfaceMasks[p].data()
                );
            }
        }
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        lastUploadedHd2dFrameId_ = hd2dFrameId;
    }

    int lightCount = multiLayer ? std::min(hd2dLayers->lightCount, Hd2dLayerFrame::kMaxLights) : 0;
    float lightPosRad[Hd2dLayerFrame::kMaxLights * 4] = {};
    float lightColInt[Hd2dLayerFrame::kMaxLights * 4] = {};
    for (int i = 0; i < lightCount; ++i) {
        const Hd2dPointLight& pt = hd2dLayers->lights[i];
        float lightDepth01 = std::clamp((pt.z + 0.30f) / 0.46f, 0.0f, 0.95f);
        lightPosRad[i * 4 + 0] = pt.x;
        lightPosRad[i * 4 + 1] = pt.y;
        lightPosRad[i * 4 + 2] = lightDepth01;
        lightPosRad[i * 4 + 3] = pt.radius;
        lightColInt[i * 4 + 0] = pt.r;
        lightColInt[i * 4 + 1] = pt.g;
        lightColInt[i * 4 + 2] = pt.b;
        lightColInt[i * 4 + 3] = pt.intensity;
    }

    auto resolveArrayLoc = [](GLuint prog, const char* baseName, const char* elem0Name) -> GLint {
        GLint loc = glGetUniformLocation(prog, baseName);
        if (loc < 0) loc = glGetUniformLocation(prog, elem0Name);
        return loc;
    };

    // Pass A: Project 3D parallax depth planes into MRT scene FBO (Color + Depth/CoC metadata)
    glBindFramebuffer(GL_FRAMEBUFFER, hd2dSceneFbo_);
    static constexpr GLenum kMrtAttachments[2] = {GL_COLOR_ATTACHMENT0, GL_COLOR_ATTACHMENT1};
    glDrawBuffers(2, kMrtAttachments);
    glViewport(0, 0, sceneW, sceneH);
    static constexpr float kClearColor[4] = {0.0f, 0.0f, 0.0f, 1.0f};
    static constexpr float kClearMeta[4] = {0.0f, 0.5f, 0.0f, 1.0f};
    glClearBufferfv(GL_COLOR, 0, kClearColor);
    glClearBufferfv(GL_COLOR, 1, kClearMeta);

    glUseProgram(hd2dPlaneProg_);
    glUniform1i(glGetUniformLocation(hd2dPlaneProg_, "uTexture"), 0);
    glUniform1i(glGetUniformLocation(hd2dPlaneProg_, "uSurfaceMask"), 1);
    glUniform1i(glGetUniformLocation(hd2dPlaneProg_, "uColorCorrection"), colorCorrection_);
    glUniform1f(glGetUniformLocation(hd2dPlaneProg_, "uLightStrength"), cfg.lightStrength);
    glUniform1f(glGetUniformLocation(hd2dPlaneProg_, "uDynamicLightStrength"), cfg.dynamicLightStrength);
    glUniform1f(glGetUniformLocation(hd2dPlaneProg_, "uWaterStrength"), cfg.waterFxStrength);
    glUniform1f(glGetUniformLocation(hd2dPlaneProg_, "uTime"), timeSec_);
    glUniform2f(glGetUniformLocation(hd2dPlaneProg_, "uCameraTilt"), camYaw, camPitch);
    glUniform1i(glGetUniformLocation(hd2dPlaneProg_, "uLightCount"), lightCount);
    glUniform4fv(resolveArrayLoc(hd2dPlaneProg_, "uLightPosRad", "uLightPosRad[0]"), Hd2dLayerFrame::kMaxLights, lightPosRad);
    glUniform4fv(resolveArrayLoc(hd2dPlaneProg_, "uLightColInt", "uLightColInt[0]"), Hd2dLayerFrame::kMaxLights, lightColInt);

    const GLint mvpLoc = glGetUniformLocation(hd2dPlaneProg_, "uMvp");
    const GLint texSizeLoc = glGetUniformLocation(hd2dPlaneProg_, "uTexSize");
    const GLint depthLoc = glGetUniformLocation(hd2dPlaneProg_, "uPlaneDepth01");
    const GLint cocLoc = glGetUniformLocation(hd2dPlaneProg_, "uPlaneCoc");
    const GLint hudLoc = glGetUniformLocation(hd2dPlaneProg_, "uIsHud");

    if (multiLayer) {
        const float yawRad = camYaw * (0.11f + 0.17f * cfg.parallaxStrength);
        const float pitchRad = camPitch * (0.08f + 0.13f * cfg.parallaxStrength) + cfg.dioramaTilt * 0.085f;
        const float depthScale = 0.70f + 1.15f * cfg.parallaxStrength;
        const float tiltZoom = 1.0f + 0.045f * std::min(1.0f, (std::fabs(yawRad) + std::fabs(pitchRad)) / 0.25f);

        glUniform2f(texSizeLoc, static_cast<float>(Hd2dLayerFrame::kWidth), static_cast<float>(Hd2dLayerFrame::kHeight));
        bindQuadAttribs(hd2dLayerQuadVbo_);

        int count = std::min(hd2dLayers->planeCount, Hd2dLayerFrame::kMaxPlanes);
        for (int p = 0; p < count; ++p) {
            if (p == 0) {
                glDisable(GL_BLEND);
            } else {
                glEnable(GL_BLEND);
                glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            }

            float zWorld = hd2dLayers->planeIsHud[p]
                ? 0.02f
                : (hd2dLayers->planeZ[p] * depthScale);
            float depth01 = hd2dLayers->planeIsHud[p]
                ? 1.0f
                : std::clamp((hd2dLayers->planeZ[p] + 0.30f) / 0.46f, 0.0f, 0.95f);

            float mvp[16];
            buildHd2dPlaneMvp(mvp, zWorld, yawRad, pitchRad, tiltZoom);
            glUniformMatrix4fv(mvpLoc, 1, GL_FALSE, mvp);
            glUniform1f(depthLoc, depth01);
            glUniform1f(cocLoc, hd2dLayers->planeCocBias[p]);
            glUniform1f(hudLoc, hd2dLayers->planeIsHud[p] ? 1.0f : 0.0f);

            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, layerTex_[p]);
            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_2D, layerMaskTex_[p]);
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        }
        glDisable(GL_BLEND);
    } else {
        // Fallback single-plane 3D cinema diorama for Mode 3/4/5 bitmaps or non-mGBA cores
        const float yawRad = camYaw * (0.07f + 0.11f * cfg.parallaxStrength);
        const float pitchRad = camPitch * (0.06f + 0.09f * cfg.parallaxStrength) + cfg.dioramaTilt * 0.11f;
        const float safetyZoom = 1.0f + 0.12f * std::min(1.0f, (std::fabs(yawRad) + std::fabs(pitchRad)) / 0.22f);

        float mvp[16];
        buildHd2dPlaneMvp(mvp, 0.0f, yawRad, pitchRad, safetyZoom);
        glDisable(GL_BLEND);
        glUniformMatrix4fv(mvpLoc, 1, GL_FALSE, mvp);
        glUniform2f(texSizeLoc, static_cast<float>(fboW_), static_cast<float>(fboH_));
        glUniform1f(depthLoc, 0.65f);
        glUniform1f(cocLoc, 0.0f);
        glUniform1f(hudLoc, 0.0f);

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, usePreprocess ? processedTex_ : rawTex_);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, fallbackMaskTex_);
        bindQuadAttribs(hd2dSingleQuadVbo_);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }

    // Pass B: Quarter-resolution (240x160) HDR Bright-Pass + 2-Pass Separable Bloom
    const bool runBloom = (cfg.bloomStrength > 0.01f && hd2dBloomProg_ != 0);
    if (runBloom) {
        glUseProgram(hd2dBloomProg_);
        glUniform1i(glGetUniformLocation(hd2dBloomProg_, "uTexture"), 0);
        glUniform1f(glGetUniformLocation(hd2dBloomProg_, "uThreshold"), 0.56f);
        const GLint passLoc = glGetUniformLocation(hd2dBloomProg_, "uPass");
        const GLint texelLoc = glGetUniformLocation(hd2dBloomProg_, "uTexelSize");
        bindQuadAttribs(fboQuadVbo_);

        // B1: Bright-pass into bloomFbo_[0] from hd2dSceneTex_
        glBindFramebuffer(GL_FRAMEBUFFER, bloomFbo_[0]);
        glViewport(0, 0, 240, 160);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, hd2dSceneTex_);
        glUniform1i(passLoc, 0);
        glUniform2f(texelLoc, 1.0f / static_cast<float>(sceneW), 1.0f / static_cast<float>(sceneH));
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

        // B2: Horizontal blur bloomTex_[0] -> bloomFbo_[1]
        glBindFramebuffer(GL_FRAMEBUFFER, bloomFbo_[1]);
        glBindTexture(GL_TEXTURE_2D, bloomTex_[0]);
        glUniform1i(passLoc, 1);
        glUniform2f(texelLoc, 1.0f / 240.0f, 1.0f / 160.0f);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

        // B3: Vertical blur bloomTex_[1] -> bloomFbo_[0]
        glBindFramebuffer(GL_FRAMEBUFFER, bloomFbo_[0]);
        glBindTexture(GL_TEXTURE_2D, bloomTex_[1]);
        glUniform1i(passLoc, 2);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    } else if (bloomAllocated_) {
        glBindFramebuffer(GL_FRAMEBUFFER, bloomFbo_[0]);
        glViewport(0, 0, 240, 160);
        glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);
    }

    // Pass C: Final HD-2D Composite (Depth-Aware Bokeh DoF + HDR Bloom + Volumetric Sun Rays)
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glViewport(viewX, viewY, viewW, viewH);
    glUseProgram(hd2dCompositeProg_);

    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, hd2dSceneTex_);
    glUniform1i(glGetUniformLocation(hd2dCompositeProg_, "uSceneTex"), 0);

    glActiveTexture(GL_TEXTURE1);
    glBindTexture(GL_TEXTURE_2D, hd2dMetaTex_);
    glUniform1i(glGetUniformLocation(hd2dCompositeProg_, "uMetaTex"), 1);

    glActiveTexture(GL_TEXTURE2);
    glBindTexture(GL_TEXTURE_2D, bloomTex_[0]);
    glUniform1i(glGetUniformLocation(hd2dCompositeProg_, "uBloomTex"), 2);

    glUniform2f(glGetUniformLocation(hd2dCompositeProg_, "uTexelSize"),
                1.0f / static_cast<float>(sceneW), 1.0f / static_cast<float>(sceneH));
    glUniform1f(glGetUniformLocation(hd2dCompositeProg_, "uBlurStrength"), cfg.blurStrength);
    glUniform1f(glGetUniformLocation(hd2dCompositeProg_, "uBloomStrength"), cfg.bloomStrength);
    glUniform1f(glGetUniformLocation(hd2dCompositeProg_, "uLightStrength"), cfg.lightStrength);
    glUniform1f(glGetUniformLocation(hd2dCompositeProg_, "uDynamicLightStrength"), cfg.dynamicLightStrength);
    glUniform1f(glGetUniformLocation(hd2dCompositeProg_, "uMultiLayer"), multiLayer ? 1.0f : 0.0f);
    glUniform2f(glGetUniformLocation(hd2dCompositeProg_, "uCameraTilt"), camYaw, camPitch);
    glUniform1f(glGetUniformLocation(hd2dCompositeProg_, "uTime"), timeSec_);
    glUniform1i(glGetUniformLocation(hd2dCompositeProg_, "uLightCount"), lightCount);
    glUniform4fv(resolveArrayLoc(hd2dCompositeProg_, "uLightPosRad", "uLightPosRad[0]"), Hd2dLayerFrame::kMaxLights, lightPosRad);
    glUniform4fv(resolveArrayLoc(hd2dCompositeProg_, "uLightColInt", "uLightColInt[0]"), Hd2dLayerFrame::kMaxLights, lightColInt);

    bindQuadAttribs(fboQuadVbo_);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    glActiveTexture(GL_TEXTURE0);
}

void GbaRenderer::renderFrame(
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
) {
    if (!glReady_) return;
    surfaceW_ = std::max(1, surfaceW);
    surfaceH_ = std::max(1, surfaceH);
    timeSec_ += (1.0f / 60.0f);

    Hd2dRenderConfig cfg;
    float yaw = 0.0f;
    float pitch = 0.0f;
    {
        std::lock_guard<std::mutex> lock(hd2dMutex_);
        cfg = hd2dConfig_;
        yaw = camYaw_;
        pitch = camPitch_;
    }

    // Handle pending custom bezel upload on GL thread
    {
        std::lock_guard<std::mutex> lock(customBezelMutex_);
        if (customBezelDirty_) {
            customBezelDirty_ = false;
            if (!pendingCustomBezel_.empty() && pendingBezelW_ > 0 && pendingBezelH_ > 0) {
                if (!customBezelTex_) {
                    glGenTextures(1, &customBezelTex_);
                    glBindTexture(GL_TEXTURE_2D, customBezelTex_);
                    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
                    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
                    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
                    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
                } else {
                    glBindTexture(GL_TEXTURE_2D, customBezelTex_);
                }
                glTexImage2D(
                    GL_TEXTURE_2D, 0, GL_RGBA8,
                    pendingBezelW_, pendingBezelH_, 0,
                    GL_RGBA, GL_UNSIGNED_BYTE, pendingCustomBezel_.data()
                );
                hasCustomBezelTex_ = true;
            } else {
                hasCustomBezelTex_ = false;
            }
            pendingCustomBezel_.clear();
        }
    }

    // Smooth ambient colors for Ambilight bezel
    if (ambient4x3) {
        for (int i = 0; i < 12; ++i) {
            smoothAmbient_[i] = smoothAmbient_[i] * 0.88f + ambient4x3[i] * 0.12f;
        }
    }

    glBindVertexArray(vao_);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_BLEND);

    const bool usePreprocess = (preprocessProg_ != 0 && interframeBlend_ > 0.001f);
    const bool hasFullViewport = (viewX == 0 && viewY == 0 && viewW == surfaceW_ && viewH == surfaceH_);

    if (rgba && srcW > 0 && srcH > 0) {
        ensureFbo(srcW, srcH);

        if (frameId != lastUploadedFrameId_) {
            std::swap(rawTex_, prevTex_);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, rawTex_);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, srcW, srcH, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
            lastUploadedFrameId_ = frameId;
        }

        if (usePreprocess) {
            glBindFramebuffer(GL_FRAMEBUFFER, processedFbo_);
            glViewport(0, 0, srcW, srcH);
            glUseProgram(preprocessProg_);

            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, rawTex_);
            glUniform1i(glGetUniformLocation(preprocessProg_, "uCurrentFrame"), 0);

            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_2D, prevTex_);
            glUniform1i(glGetUniformLocation(preprocessProg_, "uPrevFrame"), 1);

            glUniform1f(glGetUniformLocation(preprocessProg_, "uInterframeBlend"), interframeBlend_);
            bindQuadAttribs(fboQuadVbo_);
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        }
    }

    // Bind default screen framebuffer
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    if (!hasFullViewport) {
        glViewport(0, 0, surfaceW_, surfaceH_);
        glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);
    }

    const bool hd2dReady = cfg.enabled && hd2dPlaneProg_ != 0 && hd2dCompositeProg_ != 0;
    if (hd2dReady && fboW_ > 0 && fboH_ > 0 && viewW > 0 && viewH > 0) {
        renderHd2dPipeline(usePreprocess, hd2dLayers, hd2dFrameId, cfg, yaw, pitch, viewX, viewY, viewW, viewH);
    } else {
        // Original zero-overhead integer-scaled shader pass
        GLuint filterProg = filterProgs_[shaderId_] ? filterProgs_[shaderId_] : filterProgs_[0];
        if (filterProg && fboW_ > 0 && fboH_ > 0 && viewW > 0 && viewH > 0) {
            glViewport(viewX, viewY, viewW, viewH);
            glUseProgram(filterProg);

            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, usePreprocess ? processedTex_ : rawTex_);
            glUniform1i(glGetUniformLocation(filterProg, "uTexture"), 0);
            glUniform2f(glGetUniformLocation(filterProg, "uSourceSize"), static_cast<float>(fboW_), static_cast<float>(fboH_));
            glUniform2f(glGetUniformLocation(filterProg, "uOutputSize"), static_cast<float>(viewW), static_cast<float>(viewH));
            glUniform1i(glGetUniformLocation(filterProg, "uColorCorrection"), colorCorrection_);

            bindQuadAttribs(screenQuadVbo_);
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        }
    }

    // Pass 3: Pixel-aligned Bezel / Mask outside exact game viewport (skipped on full-screen 4x 960x640)
    if (bezelProg_ && !hasFullViewport) {
        glViewport(0, 0, surfaceW_, surfaceH_);
        glUseProgram(bezelProg_);

        glUniform4f(
            glGetUniformLocation(bezelProg_, "uViewportRect"),
            static_cast<float>(viewX),
            static_cast<float>(viewY),
            static_cast<float>(viewW),
            static_cast<float>(viewH)
        );
        glUniform2f(glGetUniformLocation(bezelProg_, "uSurfaceSize"), static_cast<float>(surfaceW_), static_cast<float>(surfaceH_));
        glUniform1i(glGetUniformLocation(bezelProg_, "uBezelStyle"), bezelStyle_);
        glUniform1f(glGetUniformLocation(bezelProg_, "uTime"), timeSec_);
        glUniform3fv(glGetUniformLocation(bezelProg_, "uAmbientTL"), 1, &smoothAmbient_[0]);
        glUniform3fv(glGetUniformLocation(bezelProg_, "uAmbientTR"), 1, &smoothAmbient_[3]);
        glUniform3fv(glGetUniformLocation(bezelProg_, "uAmbientBL"), 1, &smoothAmbient_[6]);
        glUniform3fv(glGetUniformLocation(bezelProg_, "uAmbientBR"), 1, &smoothAmbient_[9]);
        glUniform1i(glGetUniformLocation(bezelProg_, "uHasCustomBezel"), hasCustomBezelTex_ ? 1 : 0);

        if (hasCustomBezelTex_ && customBezelTex_) {
            glActiveTexture(GL_TEXTURE2);
            glBindTexture(GL_TEXTURE_2D, customBezelTex_);
            glUniform1i(glGetUniformLocation(bezelProg_, "uCustomBezelTex"), 2);
        }

        bindQuadAttribs(screenQuadVbo_);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }

    glBindVertexArray(0);
}
