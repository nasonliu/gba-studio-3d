#include "GbaRenderer.h"
#include <android/log.h>
#include <algorithm>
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

GbaRenderer::GbaRenderer() {
    filterProgs_.fill(0);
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

GLuint GbaRenderer::linkProgram(const char* vertSrc, const char* fragPath) {
    std::string fragSrc = loadAssetText(fragPath);
    if (fragSrc.empty()) return 0;

    GLuint vs = compileShader(GL_VERTEX_SHADER, vertSrc, "quad.vert");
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

void GbaRenderer::releaseGlResources() {
    if (!glReady_) return;
    if (vao_) glDeleteVertexArrays(1, &vao_);
    if (fboQuadVbo_) glDeleteBuffers(1, &fboQuadVbo_);
    if (screenQuadVbo_) glDeleteBuffers(1, &screenQuadVbo_);
    if (rawTex_) glDeleteTextures(1, &rawTex_);
    if (prevTex_) glDeleteTextures(1, &prevTex_);
    if (processedTex_) glDeleteTextures(1, &processedTex_);
    if (customBezelTex_) glDeleteTextures(1, &customBezelTex_);
    if (processedFbo_) glDeleteFramebuffers(1, &processedFbo_);
    if (preprocessProg_) glDeleteProgram(preprocessProg_);
    if (bezelProg_) glDeleteProgram(bezelProg_);
    for (auto& p : filterProgs_) {
        if (p) glDeleteProgram(p);
        p = 0;
    }
    vao_ = fboQuadVbo_ = screenQuadVbo_ = 0;
    rawTex_ = prevTex_ = processedTex_ = customBezelTex_ = processedFbo_ = 0;
    preprocessProg_ = bezelProg_ = 0;
    fboW_ = fboH_ = 0;
    hasCustomBezelTex_ = false;
    glReady_ = false;
}

void GbaRenderer::onSurfaceDestroyed() {
    releaseGlResources();
}

void GbaRenderer::onSurfaceCreated() {
    // Old EGL context may already be destroyed on Android pause/resume; zero handles without glDelete*.
    vao_ = fboQuadVbo_ = screenQuadVbo_ = 0;
    rawTex_ = prevTex_ = processedTex_ = customBezelTex_ = processedFbo_ = 0;
    preprocessProg_ = bezelProg_ = 0;
    filterProgs_.fill(0);
    fboW_ = fboH_ = 0;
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

    glGenVertexArrays(1, &vao_);
    glBindVertexArray(vao_);

    // Pass 1 (FBO -> FBO): non-flipped UVs
    static const float kFboQuad[] = {
        -1.0f, -1.0f, 0.0f, 0.0f,
         1.0f, -1.0f, 1.0f, 0.0f,
        -1.0f,  1.0f, 0.0f, 1.0f,
         1.0f,  1.0f, 1.0f, 1.0f,
    };
    glGenBuffers(1, &fboQuadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, fboQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(kFboQuad), kFboQuad, GL_STATIC_DRAW);

    // Pass 2 & Pass 3 (Screen): top (+1) maps to row 0 (v=0), bottom (-1) maps to v=1
    static const float kScreenQuad[] = {
        -1.0f, -1.0f, 0.0f, 1.0f,
         1.0f, -1.0f, 1.0f, 1.0f,
        -1.0f,  1.0f, 0.0f, 0.0f,
         1.0f,  1.0f, 1.0f, 0.0f,
    };
    glGenBuffers(1, &screenQuadVbo_);
    glBindBuffer(GL_ARRAY_BUFFER, screenQuadVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(kScreenQuad), kScreenQuad, GL_STATIC_DRAW);

    auto makeTex = []() -> GLuint {
        GLuint t = 0;
        glGenTextures(1, &t);
        glBindTexture(GL_TEXTURE_2D, t);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        return t;
    };

    rawTex_ = makeTex();
    prevTex_ = makeTex();
    processedTex_ = makeTex();

    glGenFramebuffers(1, &processedFbo_);
    lastUploadedFrameId_ = 0;
    glReady_ = true;
    ALOGI("GbaRenderer GLES 3.0 surface initialized.");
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

static void bindQuadAttribs(GLuint vbo) {
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));
}

void GbaRenderer::renderFrame(
    const uint8_t* rgba,
    uint32_t srcW,
    uint32_t srcH,
    uint64_t frameId,
    const float ambient4x3[12],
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
            // Preserve previous frame for interframe LCD ghosting blend before overwriting rawTex_
            std::swap(rawTex_, prevTex_);
            glBindTexture(GL_TEXTURE_2D, rawTex_);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, srcW, srcH, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
            lastUploadedFrameId_ = frameId;
        }

        // Pass 1: Preprocess (Interframe blending into 240x160 FBO; skipped when blend == 0)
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

    // Pass 2: Integer-scaled pixel-perfect game viewport with selected GBA Shader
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
