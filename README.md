# GBA Studio 3D（掌机光年 GBA · v1.8.0 HD-2D 光影、自适应震动与体感标定）

**简体中文** | [English](README_EN.md)

独立原生 Android GBA 零配置 3D 掌机博物馆前端与模拟器（Kotlin + Jetpack Compose + OpenGL ES 3.0 + AAudio + Libretro C/JNI），深度适配 **KONKR Pocket Advance（攻氪 KPA · `960×640` 原生 3:2 / 4× 点对点）**。在 v1.7.0 真 GBA PPU 多卷轴 HD-2D 景深引擎、体感陀螺仪与四级手持防抖基础上，**v1.8.0** 新增 **PPU 驱动动态点光源与 2.5D 伪法线凹凸照明 / 自动水面熔岩反光**、**全 3,500+ GBA 游戏通用自适应 HD 震动**，以及 **《转转瓦力欧》陀螺仪 1:1 实机标定与无奇点加速计防抖**。

---

## v1.8.0 核心新增：PPU 动态点光源与水面、全游戏自适应震动、瓦力欧体感 1:1 标定

### 1. PPU 驱动动态点光源 + 程序化 2.5D 伪法线凹凸 + 自动水面/岩浆反光
- **PPU 语义光源与时序动态遮罩**（[GbaLayerExtractor](app/src/main/cpp/GbaLayerExtractor.cpp)）：
  - 实时从 OAM 半透明/高亮精灵与 BG 高对比光源区域提取最多 6 盏动态点光源（自动跳过四角 HUD 与大面积不透明贴图，并做平滑帧间追踪）。
  - 每 4 帧统计 BG `PRAM` 调色板与 32-byte `VRAM` 图块哈希变化（过滤过场渐变与切图重载），生成 `288×208` `R8` 材质遮罩，自动区分 **动态水面** 与 **熔岩/自发光区域**，静态蓝绿色地毯与墙壁绝不误起波纹；`padUnpopulatedOverscanEdges()` 同步外扩遮罩边界避免过扫假水波。
- **OpenGL ES 3.0 2.5D 光照与水波管线**（[hd2d_plane.frag](app/src/main/assets/shaders/hd2d_plane.frag)、[hd2d_composite.frag](app/src/main/assets/shaders/hd2d_composite.frag)、[GbaRenderer](app/src/main/cpp/GbaRenderer.cpp)）：
  - Alpha 感知 4 采样程序化伪法线凹凸浮雕 + 主方向斜角高光 + 6 盏点光源 Lambert / Blinn-Phong 镜面高光 + 岸线安全水面波纹 / Fresnel / 焦散与熔岩热脉动；合成阶段叠加大气空气散射光晕并保持 HUD 锐利。
  - 快捷菜单 **`HD-2D 与体感`** 页新增 **动态点光源强度 / 自动水面与熔岩反光** 滑块，诊断条实时汇报当前 `光源数` 与 `水面` 识别状态。

### 2. 全游戏通用自适应 HD 震动（3,500+ GBA 游戏生效）
- **四路硬件信号融合引擎**（[GbaAdaptiveHaptics](app/src/main/cpp/GbaAdaptiveHaptics.cpp)、[LibretroCore](app/src/main/cpp/LibretroCore.cpp)、[EmulatorActivity](app/src/main/java/com/gbastudio/app/ui/emulator/EmulatorActivity.kt)）：
  - 实时融合 PPU `BG0..BG3` 反向震屏翻转（过滤正常走路与切屏跳变）、`BLDY` 瞬间高亮受击闪白、GBA PSG 声道 4 低频噪声触发（`0x78`–`0x84`，需 `ioLen >= 0x86`），以及 140Hz 一阶低通 PCM 重低音瞬态。
  - 输出 `26..105 ms` 时长调制单次脉冲（配合 5 帧冷却不応期），完美适配无振幅分级马达的掌机并模拟轻/中/重震感；遇到原生卡带震动（《转转瓦力欧》《钻头小子》）自动让位，并修复了 `consumeRumblePacked()` 中 `strong >= 32768` 的签名整型溢出 Bug。
  - 支持在系统设置（`CORE` 页）与游戏内快捷菜单 **`HD-2D 与体感`** 实时开关及调节自适应震动强度。

### 3. 《转转瓦力欧》陀螺仪 1:1 实机标定与加速计无奇点防抖
- **mGBA 放大率实机标定与防溢出**（[MotionSensorController.kt](app/src/main/java/com/gbastudio/app/input/MotionSensorController.kt)）：
  - 针对 mGBA 核心内部硬编码 `-5.5e8f` 倍率（约 `±3.90 rad/s` 即触发 `int32` ADC 饱和）的问题，在 `MotionTiltSolver.computeCoreGyroZ()` 引入 `MGBA_GYRO_BASE_SCALE = 0.28f` 标定系数、软死区（`0.04f`）与 `[-3.6f, 3.6f]` 线性限幅，让 `100%` 默认灵敏度还原原版 GBA 卡带压电陀螺仪手感。
- **加速计无物理陀螺仪掌机虚拟陀螺仪重构**：
  - 将 `computeVirtualGyroZFromAccel()` 升级为 **抗按键冲击 5.5Hz 重力预滤波（`shockTrust`） → 无 `atan2` 跨界跳变的正规化平面叉积差分（`dThetaPlane`） → 平放桌面仅响应转动变化率的防自转手腕辅助（`wFlat`） → 40ms 时间步长无关 EMA 与 `0.14 rad/s` 软死区**，并在 `recenter()` 与唤醒恢复时清零状态；手持静止不乱转、小幅微调线性跟手、急转不饱和。
- **精细调参范围**：将 **陀螺仪旋转灵敏度** 滑块范围扩展为 **`20%–250%`**、十字键步进精细化为 **`±5%`**（[AppPreferences.kt](app/src/main/java/com/gbastudio/app/data/AppPreferences.kt)、[QuickMenuOverlay.kt](app/src/main/java/com/gbastudio/app/ui/emulator/QuickMenuOverlay.kt)、[SettingsDialog.kt](app/src/main/java/com/gbastudio/app/ui/launcher/SettingsDialog.kt)）。

---

## v1.7.0 核心新增：真多卷轴 HD-2D、体感陀螺仪与防抖滤波

### 1. 真 GBA PPU 多卷轴拆解 3D 透视（全 2D 游戏适用）
- **硬件寄存器实时拆解**：通过 Libretro Memory Map 捕获实时运行中 mGBA 核心的 `IO (0x04000000)`、`PRAM (0x05000000)`、`VRAM (0x06000000)`、`OAM (0x07000000)` 内存，[GbaLayerExtractor](app/src/main/cpp/GbaLayerExtractor.cpp) 直接解析 GBA Mode 0 瓦片背景（4bpp/8bpp、`256×256..512×512` 卷轴）、Mode 1 仿射背景 `BG2`、128 个 OAM 精灵（含仿射旋转缩放与半透明）、`BLDCNT / BLDALPHA / BLDY` 混合与 `WIN0 / WIN1` 硬件窗口裁剪，拆分为 **2–4 层 `288×208`（+24px 真实图块外扩）景深平面**。
- **零伪影保护**：内置 `padUnpopulatedOverscanEdges()` 边缘像素无缝延展（避免 Mode 1 / 静态过场倾斜时出现空白边）、HUD 锐利锁定，以及 160 点 Ground-Truth 像素对照验证 + 施密特触发迟滞（`stayValid` 容差保持 + 连续 10 帧退回阈值），杜绝临界帧 30Hz 多图层跳变。

### 2. OpenGL ES 3.0 HD-2D 光学后处理与实时调参
- **三级原生 Shader 管线**（严格 `#version 300 es`）：
  - [hd2d_plane.vert](app/src/main/assets/shaders/hd2d_plane.vert) / [hd2d_plane.frag](app/src/main/assets/shaders/hd2d_plane.frag)：多目标渲染输出色彩与 `CoC / 深度 / HUD` 元数据，叠加空气透视雾效与 GBA 色彩校正矩阵。
  - [hd2d_bloom.frag](app/src/main/assets/shaders/hd2d_bloom.frag)：1/4 分辨率（`240×160`）HDR 软阈值提取与双 Pass 高斯分离泛光。
  - [hd2d_composite.frag](app/src/main/assets/shaders/hd2d_composite.frag)：12 采样 Vogel 圆盘散景虚化（自动锁定对话与状态栏 HUD 锐利度）、HDR Bloom 屏幕混合与平滑高斯定向体积阳光。
- **实时预设与诊断**：快捷菜单新增 **`HD-2D 与体感`** 分页，支持「关闭·原生」「标准 HD-2D」「强透视沙盘」「柔和光影」「自定义」切换，实时微调 **视差深度 / 散景虚化 / Bloom 泛光 / 定向阳光 / 沙盘俯角**，并直观显示实时 PPU 模式、层数与匹配度。

### 3. 《转转瓦力欧》体感陀螺仪、虚拟陀螺仪合成与震动马达
- **原生体感与震动接口**：[LibretroCore](app/src/main/cpp/LibretroCore.cpp) 完整实现 `RETRO_ENVIRONMENT_GET_SENSOR_INTERFACE`（加速度计/陀螺仪/光照）与 `RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE`（强弱双通道马达驱动系统 `Vibrator`）。
- **KPA 无实体陀螺仪深度适配**：针对仅内置 400Hz 加速度计的 KONKR Pocket Advance，[MotionTiltSolver](app/src/main/java/com/gbastudio/app/input/MotionSensorController.kt) 通过 `computeVirtualGyroZFromAccel()` 合成屏面 Z 轴角速度（v1.7.0 初版采用 `atan2` 角度展开 + Roll 倾角回退；v1.8.0 已升级为抗冲击滤波 + 正规化叉积差分与 mGBA `-5.5e8f` 1:1 实机标定），让 **《转转瓦力欧》（`RZW*`）**、**《耀西的万有引力》（`KYG*`）**、**《钻头小子》（`V49*`）** 均可在实机流畅旋转游玩并触发震动。

### 4. 四级掌机手持防抖滤波与存/读档体验完善
- **四级掌机防抖滤波**：在 [MotionSensorController.kt](app/src/main/java/com/gbastudio/app/input/MotionSensorController.kt) 串联 **线性冲击门控重力预滤波（`filterGravity` 抑制按键震动） → 连续软死区（`applySoftDeadzone`） → 速度自适应 1€ 滤波（`OneEuroAxisFilter`） → `dt` 归一化平滑输出**，加之约 12–28 秒极慢姿态自适应与游戏启动 250ms 自动居中校准，手持游玩稳如磐石、主动倾腕灵敏跟手。
- **即时存/读档可靠性与 KPA 按键修复**：
  - [LibretroCore.cpp](app/src/main/cpp/LibretroCore.cpp) 存档改为 `.tmp -> rename` 原子写入与 `retro_serialize` 缓冲扩容重试；读档后自动清空倒带栈并立即静音步进 1 帧刷新画面与 HD-2D 图层。
  - [EmulatorActivity.kt](app/src/main/java/com/gbastudio/app/ui/emulator/EmulatorActivity.kt) 与 [QuickMenuOverlay.kt](app/src/main/java/com/gbastudio/app/ui/emulator/QuickMenuOverlay.kt) 在「存读档」页同时响应 Xbox/Nintendo 两种键位上报下的 **`X / Y` 键一键读档**，增加方向键 `↑/↓` 换行选槽、加大卡片存/读触控区，并在打开菜单期间于右上角预览区显示清晰的状态提示。

---

## v1.6.0 核心特性亮点

### 1. 5 套 KPA `960×640`（3:2）原生界面主题（免重启实时切换）
在主界面按 **`START`** 进入「**界面主题**」标签（或点击顶栏 / 侧栏调色板图标），用 **`← / →`** 即可实时预览与切换：
- **K1 · 靛蓝舞台 (`k1_pocket_stage`)**：全屏 `TextureView` 3:2 实机底幕、无框 3D 展台、彩色 ABXY 提示、底部 5 卡大坞。
- **K2 · 京都画廊 (`k2_kyoto_gallery`)**：暖棉纸浅色护眼（`#F4F1EA` / `#18191D` / `#D93829`）、无底条大画框与右侧美术馆铭牌。
- **K3 · 巨幕木马 (`k3_pocket_carousel`)**：类 Switch 中央 3D / 实机巨卡木马，超高辨识度大封面浏览。
- **K4 · 精密仪台 (`k4_mini_deck`)**：左侧 L1/R1 机械竖栏 + 顶部单行工业遥测条 + 安全橙焦点十字准星检视台。
- **K5 · 像素清单 (`k5_gba_os_list`)**：左侧 6 行高速十字键目录（`↑↓` 逐行、`←→` ±6 翻页）+ 右侧 3:2 实机与 3D 展台同屏切换。

### 2. 博物馆类目精绘视觉升级（告别方块体素）
- **厂商名录（真实矢量 Brand Logo）**：通过 [StudioBrandLogos.kt](app/src/main/java/com/gbastudio/app/ui/components/StudioBrandLogos.kt) 还原 Nintendo、Capcom、Konami、Square Enix、SEGA、Atlus、Bandai Namco、Game Freak、Intelligent Systems、HAL Laboratory、Camelot、Treasure、Natsume、THQ、Ubisoft、EA Games、Activision、Atari、SNK 等 25+ 原版厂商标识。
- **法米通殿堂（绘质感金属雕塑奖杯）**：随包内置白金（35–40 分）、黄金（32–34 分）、银殿堂（30–31 分）高精度 WebP 透明雕塑奖杯。
- **系列展厅（代表角色封面 + 实机画面）**：优先匹配各系列正统旗舰作品封面（`LauncherViewModel`），主展台采用 **“实机截图氛围底幕 + 3 盒扇形官方盒绘陈列”**。
- **年代走廊 & 类型陈列**：2001–2007+ 矢量掌机硬件进化图谱（AGB-001 / Glacier / GBA SP / Famicom SP / Game Boy Micro / AGS-101）与多层金属类型徽章。
- **瓦力欧 & 40+ 系列精准归类**：修正 `瓦力欧 (AWA/AZW/RZW)` 与 `马力欧` 优先级，覆盖 40+ 经典 GBA 系列。

### 3. 静止正面向前 · 拟真 `AGB-002` 卡带与折叠纸盒（`Gba3DShowcase`）
- **稳重直立朝前展示**：取消空闲自转与悬浮晃动，默认 **正面朝前、封面朝上** 稳稳落于桌面柔和接触阴影上；触屏拖拽或 `SEL + 方向键`（右摇杆）可多角度检视盒背/卡背细节，**双击展台**或切换游戏自动回正。
- **高精度 3D 结构与物理材质**：
  - **折叠纸盒**：四边斜角折边、封面平滑包边、顶部折叠压痕线，侧脊与盒盖自动提取每作封面主色调配色。
  - **实体 `AGB-002` 卡带**：左下/右下圆角、侧边卡槽凹口、加宽弧形顶盖与左右 3 条实体握持横纹、顶部凹陷 `"GAME BOY ADVANCE"` 浮雕塑模槽、内斜坡贴纸凹槽（基于官方封面自动生成含金封章与 `AGB-XXXX` 编号的高清卡贴）、底部 `▼` 箭头凹槽、金手指接口与背部三翼螺丝孔位；透明卡壳（宝石版 / 我们的太阳 / 黄金改版等）可透视内部翡翠绿 PCB、ROM/SRAM 芯片与圆形电池。

### 4. 同名多版本聚合、外置生态与 KPA 硬件级模拟
- **同名多版本聚合 & X 键选版**：自动聚合同款游戏的 **汉化版 / 美版 / 日版 / 欧版 / 改版**，`X` 键独立切换或持久化默认运行版本。
- **Pocket Museum 外置生态 & 原生 TF 卡直读**：支持 `MANAGE_EXTERNAL_STORAGE` 与自研掌机文件浏览器，直选内部存储或外置 TF 卡 `Download` 目录，一键挂载外置图包（`images-data*.zip`）、视频包（`video-data*.zip`）与中文目录/金手指库。
- **960×640 4× 点对点 + 多核心模拟**：内置 Libretro `mGBA` / `gpSP` / `VBA-M`（`arm64-v8a` + `armeabi-v7a`），自带 HLE BIOS 与 19 个 GLSL ES 3.00 着色器（含 `LCD-4x 攻氪黄金点阵` 等 15 款滤镜 + 4 个 HD-2D 管线着色器），全套离线库涵盖 `3,510` 款游戏、`59` 条改版、`515` 组 `7,020` 条金手指、`4,654` 张 WebP 封面及 `4,468` 张 WebP 截图。

---

## 掌机快捷按键一览

### 博物馆大厅 / 展馆按键
| 模式 | 按键 | 功能 |
| --- | --- | --- |
| **全局** | `L1 / R1` | 切换顶部 / 左侧博物馆大类 |
| **全局** | `START` | 打开 / 关闭系统设置中心（默认定位「界面主题」页，可 `←/→` 实时切主题） |
| **全局** | `SELECT（轻按）` | 展开 / 收起全拼（如 `bkm`）与中英文搜索框 |
| **第一层（展馆封面墙）** | `方向键` / `A` | 选择展馆 / 进入展馆 |
| **第二层（聚合藏品台）** | `A` / `B` | 启动当前激活版本 / 返回上一层展馆墙 |
| **第二层（聚合藏品台）** | `X` / `Y` | 多版本选版（单版本时为收藏） / 打开档案与金手指 |
| **第二层（聚合藏品台）** | `L2 / R2` | 切换 3D 展台 / CoverFlow / 倾斜网格 / 影院视图 |
| **第二层（3D 展台）** | `右摇杆 / SEL + 方向 / 触屏拖拽` | 旋转检视 3D 包装盒与 `AGB-002` 卡带（**双击展台**回正） |

### KPA 游戏中与快捷菜单按键
| 场景 | 按键 | 功能 |
| --- | --- | --- |
| **游戏中** | `R2`（按住） | 3 倍速快进 |
| **游戏中** | `L2`（按住） | 内存倒带（Rewind） |
| **游戏中** | `LC` / `RC` | 一键即时存档 / 呼出游戏内快捷菜单 |
| **游戏中** | `X / Y`（按住） | 连发 A / 连发 B（Turbo A/B） |
| **游戏中** | `Select + R1 / L1` | 组合键即时存档 / 读档 |
| **快捷菜单** | `L1 / R1` | 切换「存读档 / 滤镜 / HD-2D 与体感 / 点对点 / 金手指 / 核心」页 |
| **快捷菜单·存读档** | `←→↑↓` / `A` / `X 或 Y` | 选槽 / 保存到当前槽 / 一键读取当前槽 |
| **快捷菜单·HD-2D** | `↑↓` / `←→` / `A` | 选参数行 / 切预设或微调滑块 / **一键居中校准视角** |

---

## 从源码构建与验证

确保本机已配置 Android SDK 34、NDK 26.3 与 JDK 17（可通过环境变量或 [scripts/env.sh](scripts/env.sh) 将构建目录指向 HFS+/APFS 卷）：

```bash
source scripts/env.sh
python3 tools/verify_shaders.py
python3 tools/verify_assets.py
./gradlew --no-daemon testDebugUnitTest assembleRelease
```

打包完成后，Release APK 可在 [Releases](../../releases) 下载或于本地 `output/` 目录获取。
