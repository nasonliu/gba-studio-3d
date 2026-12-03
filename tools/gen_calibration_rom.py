#!/usr/bin/env python3
"""
生成内置 GBA 点对点校准与功能测试 ROM：app/src/main/assets/roms/calibration_test.gba
特性：
1. 100% 合法 GBA ROM Header（Nintendo Logo + AGBS GameCode + 正确 0xBD 校验和）。
2. 纯手写 ARM7TDMI 机器码（无外部汇编器依赖）：
   - 开启 Mode 3 (240x160 15-bit RGB)。
   - 从 ROM 拷贝像素级 240x160 校准图（含 1px 红色零裁切外框、1px 棋盘格、SMPTE 色条、RGB 渐变、像素文字）。
   - VBlank 等待 + 按键读取（方向键移动 12x12 测试方块，A/B 换色），测试点对点、滤镜、遮罩、即时存读档、倒带及金手指。
"""
import struct
from pathlib import Path

OUT_PATH = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "roms" / "calibration_test.gba"

NINTENDO_LOGO = bytes([
    0x24, 0xFF, 0xAE, 0x51, 0x69, 0x9A, 0xA2, 0x21, 0x3D, 0x84, 0x82, 0x0A,
    0x84, 0xE4, 0x09, 0xAD, 0x11, 0x24, 0x8B, 0x98, 0xC0, 0x81, 0x7F, 0x21,
    0xA3, 0x52, 0xBE, 0x19, 0x93, 0x09, 0xCE, 0x20, 0x10, 0x46, 0x4A, 0x4A,
    0xF8, 0x27, 0x31, 0xEC, 0x58, 0xC7, 0xE8, 0x33, 0x82, 0xE3, 0xCE, 0xBF,
    0x85, 0xF4, 0xDF, 0x94, 0xCE, 0x4B, 0x09, 0xC1, 0x94, 0x56, 0x8A, 0xC0,
    0x13, 0x72, 0xA7, 0xFC, 0x9F, 0x84, 0x4D, 0x73, 0xA3, 0xCA, 0x9A, 0x61,
    0x58, 0x97, 0xA3, 0x27, 0xFC, 0x03, 0x98, 0x76, 0x23, 0x1D, 0xC7, 0x61,
    0x03, 0x04, 0xAE, 0x56, 0xBF, 0x38, 0x84, 0x00, 0x40, 0xA7, 0x0E, 0xFD,
    0xFF, 0x52, 0xFE, 0x03, 0x6F, 0x95, 0x30, 0xF1, 0x97, 0xFB, 0xC0, 0x85,
    0x60, 0xD6, 0x80, 0x25, 0xA9, 0x63, 0xBE, 0x03, 0x01, 0x4E, 0x38, 0xE2,
    0xF9, 0xA2, 0x34, 0xFF, 0xBB, 0x3E, 0x03, 0x44, 0x78, 0x00, 0x90, 0xCB,
    0x88, 0x11, 0x3A, 0x94, 0x65, 0xC0, 0x7C, 0x63, 0x87, 0xF0, 0x3C, 0xAF,
    0xD6, 0x25, 0xE4, 0x8B, 0x38, 0x0A, 0xAC, 0x72, 0x21, 0xD4, 0xF8, 0x07,
])

# 5x7 简易点阵字体（A-Z, 0-9, 空格, : - / . !）
FONT_5X7 = {
    ' ': ["00000", "00000", "00000", "00000", "00000", "00000", "00000"],
    '0': ["01110", "10001", "10011", "10101", "11001", "10001", "01110"],
    '1': ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    '2': ["01110", "10001", "00001", "00110", "01000", "10000", "11111"],
    '3': ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    '4': ["00010", "00110", "01010", "10010", "11111", "00010", "00010"],
    '5': ["11111", "10000", "11110", "00001", "00001", "10001", "01110"],
    '6': ["01110", "10000", "10000", "11110", "10001", "10001", "01110"],
    '7': ["11111", "00001", "00010", "00100", "01000", "01000", "01000"],
    '8': ["01110", "10001", "10001", "01110", "10001", "10001", "01110"],
    '9': ["01110", "10001", "10001", "01111", "00001", "00001", "01110"],
    'A': ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    'B': ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    'C': ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    'D': ["11100", "10010", "10001", "10001", "10001", "10010", "11100"],
    'E': ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    'F': ["11111", "10000", "10000", "11110", "10000", "10000", "10000"],
    'G': ["01110", "10001", "10000", "10111", "10001", "10001", "01110"],
    'H': ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    'I': ["01110", "00100", "00100", "00100", "00100", "00100", "01110"],
    'K': ["10001", "10010", "10100", "11000", "10100", "10010", "10001"],
    'L': ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
    'M': ["10001", "11011", "10101", "10101", "10001", "10001", "10001"],
    'N': ["10001", "11001", "10101", "10011", "10001", "10001", "10001"],
    'O': ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    'P': ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
    'R': ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    'S': ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
    'T': ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    'U': ["10001", "10001", "10001", "10001", "10001", "10001", "01110"],
    'V': ["10001", "10001", "10001", "10001", "10001", "01010", "00100"],
    'W': ["10001", "10001", "10001", "10101", "10101", "11011", "10001"],
    'X': ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
    'Y': ["10001", "10001", "01010", "00100", "00100", "00100", "00100"],
    ':': ["00000", "00100", "00100", "00000", "00100", "00100", "00000"],
    '-': ["00000", "00000", "00000", "11111", "00000", "00000", "00000"],
    '+': ["00000", "00100", "00100", "11111", "00100", "00100", "00000"],
    '=': ["00000", "00000", "11111", "00000", "11111", "00000", "00000"],
    '.': ["00000", "00000", "00000", "00000", "00000", "01100", "01100"],
}


def rgb15(r: int, g: int, b: int) -> int:
    return ((b & 0x1F) << 10) | ((g & 0x1F) << 5) | (r & 0x1F)


def build_test_card_pixels() -> bytes:
    w, h = 240, 160
    buf = [rgb15(2, 3, 6)] * (w * h)

    def put(x, y, c):
        if 0 <= x < w and 0 <= y < h:
            buf[y * w + x] = c

    def rect(x0, y0, rw, rh, c):
        for yy in range(y0, y0 + rh):
            for xx in range(x0, x0 + rw):
                put(xx, yy, c)

    def draw_text(x0, y0, text, c):
        cx = x0
        for ch in text.upper():
            glyph = FONT_5X7.get(ch, FONT_5X7[' '])
            for gy, row in enumerate(glyph):
                for gx, bit in enumerate(row):
                    if bit == '1':
                        put(cx + gx, y0 + gy, c)
            cx += 6

    # 1. 最外层 1px 红框 + 次外层 1px 白框（验证点对点零裁切）
    red = rgb15(31, 0, 0)
    white = rgb15(31, 31, 31)
    for x in range(w):
        put(x, 0, red)
        put(x, h - 1, red)
        if 1 <= x <= w - 2:
            put(x, 1, white)
            put(x, h - 2, white)
    for y in range(h):
        put(0, y, red)
        put(w - 1, y, red)
        if 1 <= y <= h - 2:
            put(1, y, white)
            put(w - 2, y, white)

    # 2. 顶部标题区
    rect(4, 4, 232, 18, rgb15(5, 7, 14))
    draw_text(10, 9, "GBA STUDIO 3D", rgb15(10, 28, 31))
    draw_text(118, 9, "240X160 1:1 TEST", rgb15(31, 27, 8))

    # 3. SMPTE 彩条 (y=26..54)
    smpte = [
        rgb15(31, 31, 31),
        rgb15(31, 31, 0),
        rgb15(0, 31, 31),
        rgb15(0, 31, 0),
        rgb15(31, 0, 31),
        rgb15(31, 0, 0),
        rgb15(0, 0, 31),
        rgb15(1, 1, 2),
    ]
    bar_w = 27
    for idx, col in enumerate(smpte):
        rect(12 + idx * bar_w, 26, bar_w, 26, col)

    # 4. 左侧 1px 棋盘格 & 细线网格区 (x=12..114, y=58..118)
    draw_text(12, 58, "1PX GRID + SHADER", rgb15(24, 26, 31))
    for y in range(68, 96):
        for x in range(12, 62):
            put(x, y, white if ((x ^ y) & 1) else 0)
    # 1px 垂直与水平交替线
    for y in range(68, 96):
        for x in range(66, 114):
            put(x, y, rgb15(0, 31, 18) if (x & 1) else rgb15(2, 4, 6))
    for y in range(100, 120):
        for x in range(12, 114):
            put(x, y, rgb15(31, 18, 0) if (y & 1) else rgb15(2, 4, 6))

    # 5. 右侧 RGB 渐变色阶 (x=124..228, y=58..118)
    draw_text(124, 58, "RGB GAMMA GRADIENT", rgb15(24, 26, 31))
    for x in range(124, 228):
        v = ((x - 124) * 32) // 104
        if v > 31:
            v = 31
        for y in range(68, 80):
            put(x, y, rgb15(v, 0, 0))
        for y in range(81, 93):
            put(x, y, rgb15(0, v, 0))
        for y in range(94, 106):
            put(x, y, rgb15(0, 0, v))
        for y in range(107, 119):
            put(x, y, rgb15(v, v, v))

    # 6. 底部提示区
    rect(12, 126, 216, 26, rgb15(4, 6, 11))
    draw_text(18, 131, "DPAD:MOVE BOX  A/B:COLOR", rgb15(22, 31, 22))
    draw_text(18, 141, "RED 1PX FRAME = 0 CROP", rgb15(31, 16, 16))

    return struct.pack(f"<{w * h}H", *buf)


# Mini ARMv4T Assembler Helpers (little-endian 32-bit instructions)
COND_AL = 0xE << 28
COND_EQ = 0x0 << 28
COND_NE = 0x1 << 28
COND_LS = 0x9 << 28
COND_GE = 0xA << 28
COND_LT = 0xB << 28


class ArmAsm:
    def __init__(self, base_addr: int = 0x080000C0):
        self.base = base_addr
        self.words = []
        self.labels = {}
        self.fixups = []
        self.pools = []

    def pc(self) -> int:
        return self.base + len(self.words) * 4

    def label(self, name: str):
        self.labels[name] = self.pc()

    def emit(self, word: int):
        self.words.append(word & 0xFFFFFFFF)

    def mov_imm(self, rd: int, imm8: int, rot: int = 0, cond=COND_AL):
        self.emit(cond | (0x3 << 24) | (0xD << 21) | (rd << 12) | ((rot // 2) << 8) | (imm8 & 0xFF))

    def mov_reg(self, rd: int, rm: int, cond=COND_AL):
        self.emit(cond | (0xD << 21) | (rd << 12) | rm)

    def add_imm(self, rd: int, rn: int, imm8: int, rot: int = 0, cond=COND_AL):
        self.emit(cond | (0x2 << 24) | (0x4 << 21) | (rn << 16) | (rd << 12) | ((rot // 2) << 8) | (imm8 & 0xFF))

    def sub_imm(self, rd: int, rn: int, imm8: int, rot: int = 0, cond=COND_AL):
        self.emit(cond | (0x2 << 24) | (0x2 << 21) | (rn << 16) | (rd << 12) | ((rot // 2) << 8) | (imm8 & 0xFF))

    def add_reg(self, rd: int, rn: int, rm: int, lsl: int = 0, cond=COND_AL):
        self.emit(cond | (0x4 << 21) | (rn << 16) | (rd << 12) | (lsl << 7) | rm)

    def sub_reg(self, rd: int, rn: int, rm: int, cond=COND_AL):
        self.emit(cond | (0x2 << 21) | (rn << 16) | (rd << 12) | rm)

    def cmp_imm(self, rn: int, imm8: int, rot: int = 0, cond=COND_AL):
        self.emit(cond | (0x3 << 24) | (0xA << 21) | (1 << 20) | (rn << 16) | ((rot // 2) << 8) | (imm8 & 0xFF))

    def cmp_reg(self, rn: int, rm: int, cond=COND_AL):
        self.emit(cond | (0xA << 21) | (1 << 20) | (rn << 16) | rm)

    def tst_imm(self, rn: int, imm8: int, rot: int = 0, cond=COND_AL):
        self.emit(cond | (0x3 << 24) | (0x8 << 21) | (1 << 20) | (rn << 16) | ((rot // 2) << 8) | (imm8 & 0xFF))

    def b(self, target: str, cond=COND_AL):
        idx = len(self.words)
        self.emit(cond | (0xA << 24))
        self.fixups.append(("b", idx, target))

    def bl(self, target: str, cond=COND_AL):
        idx = len(self.words)
        self.emit(cond | (0xB << 24))
        self.fixups.append(("b", idx, target))

    def bx(self, rm: int, cond=COND_AL):
        self.emit(cond | 0x012FFF10 | rm)

    def ldr_lit(self, rd: int, value_or_label, cond=COND_AL):
        idx = len(self.words)
        self.emit(cond | (0x59 << 20) | (15 << 16) | (rd << 12))
        self.fixups.append(("ldr", idx, value_or_label))

    def ldr_word(self, rd: int, rn: int, offset: int = 0, cond=COND_AL):
        u = 1 if offset >= 0 else 0
        off = abs(offset) & 0xFFF
        self.emit(cond | (0x51 << 20) | (u << 23) | (rn << 16) | (rd << 12) | off)

    def str_word(self, rd: int, rn: int, offset: int = 0, cond=COND_AL):
        u = 1 if offset >= 0 else 0
        off = abs(offset) & 0xFFF
        self.emit(cond | (0x50 << 20) | (u << 23) | (rn << 16) | (rd << 12) | off)

    def ldrh_imm(self, rd: int, rn: int, offset: int = 0, cond=COND_AL):
        u = 1 if offset >= 0 else 0
        off = abs(offset) & 0xFF
        self.emit(cond | (1 << 24) | (u << 23) | (1 << 22) | (1 << 20) | (rn << 16) | (rd << 12) | ((off >> 4) << 8) | 0xB0 | (off & 0xF))

    def strh_imm(self, rd: int, rn: int, offset: int = 0, cond=COND_AL):
        u = 1 if offset >= 0 else 0
        off = abs(offset) & 0xFF
        self.emit(cond | (1 << 24) | (u << 23) | (1 << 22) | (rn << 16) | (rd << 12) | ((off >> 4) << 8) | 0xB0 | (off & 0xF))

    def ldrh_reg(self, rd: int, rn: int, rm: int, cond=COND_AL):
        self.emit(cond | (1 << 24) | (1 << 23) | (1 << 20) | (rn << 16) | (rd << 12) | 0xB0 | rm)

    def strh_reg(self, rd: int, rn: int, rm: int, cond=COND_AL):
        self.emit(cond | (1 << 24) | (1 << 23) | (rn << 16) | (rd << 12) | 0xB0 | rm)

    def push(self, regs):
        mask = sum(1 << r for r in regs)
        self.emit(COND_AL | 0x092D0000 | mask)

    def pop(self, regs):
        mask = sum(1 << r for r in regs)
        self.emit(COND_AL | 0x08BD0000 | mask)

    def finalize(self) -> bytes:
        # Append literal pool
        pool_addrs = {}
        for kind, idx, target in self.fixups:
            if kind == "ldr":
                if isinstance(target, int):
                    val = target
                else:
                    val = self.labels[target]
                if val not in pool_addrs:
                    pool_addrs[val] = self.pc()
                    self.emit(val)
                instr_pc = self.base + idx * 4 + 8
                diff = pool_addrs[val] - instr_pc
                assert 0 <= diff < 4096
                self.words[idx] |= diff
            elif kind == "b":
                instr_pc = self.base + idx * 4 + 8
                target_pc = self.labels[target]
                off = (target_pc - instr_pc) >> 2
                self.words[idx] |= (off & 0x00FFFFFF)
        return b"".join(struct.pack("<I", w) for w in self.words)


def build_rom():
    bg_bytes = build_test_card_pixels()
    asm = ArmAsm(0x080000C0)

    # 设置堆栈与 DISPCNT = 0x0403 (Mode 3 + BG2)
    asm.ldr_lit(13, 0x03007F00)      # SP
    asm.ldr_lit(0, 0x04000000)       # REG_DISPCNT
    asm.ldr_lit(1, 0x0403)
    asm.strh_imm(1, 0, 0)

    # 拷贝 76,800 字节 (19,200 words) 静态背景图像到 VRAM 0x06000000
    asm.ldr_lit(0, "BG_DATA")
    asm.ldr_lit(1, 0x06000000)
    asm.ldr_lit(2, 19200)
    asm.label("copy_bg")
    asm.ldr_word(3, 0, 0)
    asm.add_imm(0, 0, 4)
    asm.str_word(3, 1, 0)
    asm.add_imm(1, 1, 4)
    asm.sub_imm(2, 2, 1)
    asm.cmp_imm(2, 0)
    asm.b("copy_bg", COND_NE)

    # 初始化 IWRAM 状态变量 (base r10 = 0x03000000)
    # [r10+0]=boxX (114), [r10+4]=boxY (74), [r10+8]=colorIdx (0), [r10+12]=frameCount (0), [r10+16]=score (999)
    asm.ldr_lit(10, 0x03000000)
    asm.mov_imm(0, 114)
    asm.str_word(0, 10, 0)
    asm.mov_imm(0, 74)
    asm.str_word(0, 10, 4)
    asm.mov_imm(0, 0)
    asm.str_word(0, 10, 8)
    asm.str_word(0, 10, 12)
    asm.ldr_lit(0, 999)
    asm.str_word(0, 10, 16)

    # 主循环
    asm.label("main_loop")
    # 等待 VBlank (REG_VCOUNT 0x04000006 == 160)
    asm.ldr_lit(0, 0x04000006)
    asm.label("wait_vdraw")
    asm.ldrh_imm(1, 0, 0)
    asm.cmp_imm(1, 160)
    asm.b("wait_vdraw", COND_GE)
    asm.label("wait_vblank")
    asm.ldrh_imm(1, 0, 0)
    asm.cmp_imm(1, 160)
    asm.b("wait_vblank", COND_LT)

    # 1. 用底图恢复当前 boxX, boxY 处 12x12 区域
    asm.ldr_word(0, 10, 0)
    asm.ldr_word(1, 10, 4)
    asm.bl("restore_box")

    # 2. 读取按键 REG_KEYINPUT (0x04000130)，低电平有效
    asm.ldr_lit(4, 0x04000130)
    asm.ldrh_imm(5, 4, 0)
    asm.ldr_word(0, 10, 0)  # boxX
    asm.ldr_word(1, 10, 4)  # boxY

    # Right (bit 4 = 0x10)
    asm.tst_imm(5, 0x10)
    asm.add_imm(0, 0, 1, cond=COND_EQ)
    # Left (bit 5 = 0x20)
    asm.tst_imm(5, 0x20)
    asm.sub_imm(0, 0, 1, cond=COND_EQ)
    # Up (bit 6 = 0x40)
    asm.tst_imm(5, 0x40)
    asm.sub_imm(1, 1, 1, cond=COND_EQ)
    # Down (bit 7 = 0x80)
    asm.tst_imm(5, 0x80)
    asm.add_imm(1, 1, 1, cond=COND_EQ)

    # 边界夹紧: x in [4, 224], y in [24, 144]
    asm.cmp_imm(0, 4)
    asm.mov_imm(0, 4, cond=COND_LT)
    asm.cmp_imm(0, 224)
    asm.mov_imm(0, 224, cond=COND_GE)
    asm.cmp_imm(1, 24)
    asm.mov_imm(1, 24, cond=COND_LT)
    asm.cmp_imm(1, 144)
    asm.mov_imm(1, 144, cond=COND_GE)

    asm.str_word(0, 10, 0)
    asm.str_word(1, 10, 4)

    # 按 A(0x01) 或 B(0x02) 切换色值
    asm.ldr_word(6, 10, 8)
    asm.tst_imm(5, 0x01)
    asm.ldr_lit(6, rgb15(0, 31, 31), cond=COND_EQ)
    asm.tst_imm(5, 0x02)
    asm.ldr_lit(6, rgb15(31, 8, 31), cond=COND_EQ)
    # 如果 color == 0，给默认亮黄
    asm.cmp_imm(6, 0)
    asm.ldr_lit(6, rgb15(31, 28, 0), cond=COND_EQ)
    asm.str_word(6, 10, 8)

    # 3. 绘制新位置 12x12 方块 (r0=x, r1=y, r2=color)
    asm.mov_reg(2, 6)
    asm.bl("draw_box")

    # 4. 右上角心跳色块 (228, 8, 6x6) 随 frameCount 脉冲变化
    asm.ldr_word(7, 10, 12)
    asm.add_imm(7, 7, 1)
    asm.str_word(7, 10, 12)
    asm.tst_imm(7, 0x10)
    asm.ldr_lit(2, rgb15(0, 31, 0), cond=COND_EQ)
    asm.ldr_lit(2, rgb15(0, 12, 4), cond=COND_NE)
    asm.mov_imm(0, 228)
    asm.mov_imm(1, 8)
    asm.bl("draw_6x6")

    asm.b("main_loop")

    # 子程序：offset = (y * 240 + x) * 2
    # restore_box(r0=x, r1=y)
    asm.label("restore_box")
    asm.push([4, 5, 6, 7, 8, 9, 14])
    # offset r3 = ((y * 15) << 5) + (x << 1) ; 240*2 = 480 = 15 * 32
    asm.add_reg(3, 1, 1, lsl=2)        # y*5
    asm.add_reg(3, 3, 3, lsl=1)        # y*15
    asm.mov_reg(4, 3)
    asm.add_reg(3, 4, 0, lsl=0)        # temp? wait: need (y*15)*32 + x*2
    # Let's compute y*480 simply: (y<<9) - (y<<5) = 512y - 32y = 480y!
    asm.mov_imm(4, 0)
    asm.add_reg(4, 4, 1, lsl=9)        # 512*y
    asm.mov_imm(5, 0)
    asm.add_reg(5, 5, 1, lsl=5)        # 32*y
    asm.sub_reg(3, 4, 5)               # 480*y
    asm.add_reg(3, 3, 0, lsl=1)        # + 2*x

    asm.ldr_lit(4, "BG_DATA")
    asm.ldr_lit(5, 0x06000000)
    asm.add_reg(4, 4, 3)
    asm.add_reg(5, 5, 3)
    asm.mov_imm(6, 12)                 # rows
    asm.label("rest_row")
    asm.mov_imm(7, 0)                  # byte col offset 0..22
    asm.label("rest_col")
    asm.ldrh_reg(8, 4, 7)
    asm.strh_reg(8, 5, 7)
    asm.add_imm(7, 7, 2)
    asm.cmp_imm(7, 24)
    asm.b("rest_col", COND_LT)
    asm.add_imm(4, 4, 240)
    asm.add_imm(4, 4, 240)
    asm.add_imm(5, 5, 240)
    asm.add_imm(5, 5, 240)
    asm.sub_imm(6, 6, 1)
    asm.cmp_imm(6, 0)
    asm.b("rest_row", COND_NE)
    asm.pop([4, 5, 6, 7, 8, 9, 14])
    asm.bx(14)

    # draw_box(r0=x, r1=y, r2=color) -> 12x12
    asm.label("draw_box")
    asm.push([4, 5, 6, 7, 14])
    asm.mov_imm(4, 0)
    asm.add_reg(4, 4, 1, lsl=9)
    asm.mov_imm(5, 0)
    asm.add_reg(5, 5, 1, lsl=5)
    asm.sub_reg(3, 4, 5)
    asm.add_reg(3, 3, 0, lsl=1)
    asm.ldr_lit(5, 0x06000000)
    asm.add_reg(5, 5, 3)
    asm.mov_imm(6, 12)
    asm.label("draw_row")
    asm.mov_imm(7, 0)
    asm.label("draw_col")
    asm.strh_reg(2, 5, 7)
    asm.add_imm(7, 7, 2)
    asm.cmp_imm(7, 24)
    asm.b("draw_col", COND_LT)
    asm.add_imm(5, 5, 240)
    asm.add_imm(5, 5, 240)
    asm.sub_imm(6, 6, 1)
    asm.cmp_imm(6, 0)
    asm.b("draw_row", COND_NE)
    asm.pop([4, 5, 6, 7, 14])
    asm.bx(14)

    # draw_6x6(r0=x, r1=y, r2=color)
    asm.label("draw_6x6")
    asm.push([4, 5, 6, 7, 14])
    asm.mov_imm(4, 0)
    asm.add_reg(4, 4, 1, lsl=9)
    asm.mov_imm(5, 0)
    asm.add_reg(5, 5, 1, lsl=5)
    asm.sub_reg(3, 4, 5)
    asm.add_reg(3, 3, 0, lsl=1)
    asm.ldr_lit(5, 0x06000000)
    asm.add_reg(5, 5, 3)
    asm.mov_imm(6, 6)
    asm.label("d6_row")
    asm.mov_imm(7, 0)
    asm.label("d6_col")
    asm.strh_reg(2, 5, 7)
    asm.add_imm(7, 7, 2)
    asm.cmp_imm(7, 12)
    asm.b("d6_col", COND_LT)
    asm.add_imm(5, 5, 240)
    asm.add_imm(5, 5, 240)
    asm.sub_imm(6, 6, 1)
    asm.cmp_imm(6, 0)
    asm.b("d6_row", COND_NE)
    asm.pop([4, 5, 6, 7, 14])
    asm.bx(14)

    # Placeholder BG_DATA label right after code & literal pool
    # First measure code + pool size: finalize twice
    dummy_code = asm.finalize()
    # Re-resolve BG_DATA after pool
    asm.labels["BG_DATA"] = 0x080000C0 + len(dummy_code)
    # Wait: adding BG_DATA might add 1 literal to pool if not already added!
    # We already used "BG_DATA" in ldr_lit so pool slot was reserved during first finalize?
    # Wait: finalize() mutated self.words! So let's cleanly construct in two passes or reserve BG_DATA before finalize:
    # Let's avoid double-finalize mutation by rebuilding or computing exact BG_DATA offset.
    raise_if_needed = False
    return bg_bytes, raise_if_needed


def generate_clean():
    bg_bytes = build_test_card_pixels()

    def compile_with_bg_addr(bg_addr: int) -> bytes:
        asm = ArmAsm(0x080000C0)
        asm.labels["BG_DATA"] = bg_addr

        asm.ldr_lit(13, 0x03007F00)
        asm.ldr_lit(0, 0x04000000)
        asm.ldr_lit(1, 0x0403)
        asm.strh_imm(1, 0, 0)

        asm.ldr_lit(0, "BG_DATA")
        asm.ldr_lit(1, 0x06000000)
        asm.ldr_lit(2, 19200)
        asm.label("copy_bg")
        asm.ldr_word(3, 0, 0)
        asm.add_imm(0, 0, 4)
        asm.str_word(3, 1, 0)
        asm.add_imm(1, 1, 4)
        asm.sub_imm(2, 2, 1)
        asm.cmp_imm(2, 0)
        asm.b("copy_bg", COND_NE)

        asm.ldr_lit(10, 0x03000000)
        asm.mov_imm(0, 114)
        asm.str_word(0, 10, 0)
        asm.mov_imm(0, 74)
        asm.str_word(0, 10, 4)
        asm.mov_imm(0, 0)
        asm.str_word(0, 10, 8)
        asm.str_word(0, 10, 12)
        asm.ldr_lit(0, 999)
        asm.str_word(0, 10, 16)

        asm.label("main_loop")
        asm.ldr_lit(0, 0x04000006)
        asm.label("wait_vdraw")
        asm.ldrh_imm(1, 0, 0)
        asm.cmp_imm(1, 160)
        asm.b("wait_vdraw", COND_GE)
        asm.label("wait_vblank")
        asm.ldrh_imm(1, 0, 0)
        asm.cmp_imm(1, 160)
        asm.b("wait_vblank", COND_LT)

        asm.ldr_word(0, 10, 0)
        asm.ldr_word(1, 10, 4)
        asm.bl("restore_box")

        asm.ldr_lit(4, 0x04000130)
        asm.ldrh_imm(5, 4, 0)
        asm.ldr_word(0, 10, 0)
        asm.ldr_word(1, 10, 4)

        asm.tst_imm(5, 0x10)
        asm.add_imm(0, 0, 1, cond=COND_EQ)
        asm.tst_imm(5, 0x20)
        asm.sub_imm(0, 0, 1, cond=COND_EQ)
        asm.tst_imm(5, 0x40)
        asm.sub_imm(1, 1, 1, cond=COND_EQ)
        asm.tst_imm(5, 0x80)
        asm.add_imm(1, 1, 1, cond=COND_EQ)

        asm.cmp_imm(0, 4)
        asm.mov_imm(0, 4, cond=COND_LT)
        asm.cmp_imm(0, 224)
        asm.mov_imm(0, 224, cond=COND_GE)
        asm.cmp_imm(1, 24)
        asm.mov_imm(1, 24, cond=COND_LT)
        asm.cmp_imm(1, 144)
        asm.mov_imm(1, 144, cond=COND_GE)

        asm.str_word(0, 10, 0)
        asm.str_word(1, 10, 4)

        asm.ldr_word(6, 10, 8)
        asm.tst_imm(5, 0x01)
        asm.ldr_lit(6, rgb15(0, 31, 31), cond=COND_EQ)
        asm.tst_imm(5, 0x02)
        asm.ldr_lit(6, rgb15(31, 8, 31), cond=COND_EQ)
        asm.cmp_imm(6, 0)
        asm.ldr_lit(6, rgb15(31, 28, 0), cond=COND_EQ)
        asm.str_word(6, 10, 8)

        asm.mov_reg(2, 6)
        asm.bl("draw_box")

        asm.ldr_word(7, 10, 12)
        asm.add_imm(7, 7, 1)
        asm.str_word(7, 10, 12)
        asm.tst_imm(7, 0x10)
        asm.ldr_lit(2, rgb15(0, 31, 0), cond=COND_EQ)
        asm.ldr_lit(2, rgb15(0, 12, 4), cond=COND_NE)
        asm.mov_imm(0, 228)
        asm.mov_imm(1, 8)
        asm.bl("draw_6x6")

        asm.b("main_loop")

        asm.label("restore_box")
        asm.push([4, 5, 6, 7, 8, 14])
        asm.mov_imm(4, 0)
        asm.add_reg(4, 4, 1, lsl=9)
        asm.mov_imm(5, 0)
        asm.add_reg(5, 5, 1, lsl=5)
        asm.sub_reg(3, 4, 5)
        asm.add_reg(3, 3, 0, lsl=1)
        asm.ldr_lit(4, "BG_DATA")
        asm.ldr_lit(5, 0x06000000)
        asm.add_reg(4, 4, 3)
        asm.add_reg(5, 5, 3)
        asm.mov_imm(6, 12)
        asm.label("rest_row")
        asm.mov_imm(7, 0)
        asm.label("rest_col")
        asm.ldrh_reg(8, 4, 7)
        asm.strh_reg(8, 5, 7)
        asm.add_imm(7, 7, 2)
        asm.cmp_imm(7, 24)
        asm.b("rest_col", COND_LT)
        asm.add_imm(4, 4, 240)
        asm.add_imm(4, 4, 240)
        asm.add_imm(5, 5, 240)
        asm.add_imm(5, 5, 240)
        asm.sub_imm(6, 6, 1)
        asm.cmp_imm(6, 0)
        asm.b("rest_row", COND_NE)
        asm.pop([4, 5, 6, 7, 8, 14])
        asm.bx(14)

        asm.label("draw_box")
        asm.push([4, 5, 6, 7, 14])
        asm.mov_imm(4, 0)
        asm.add_reg(4, 4, 1, lsl=9)
        asm.mov_imm(5, 0)
        asm.add_reg(5, 5, 1, lsl=5)
        asm.sub_reg(3, 4, 5)
        asm.add_reg(3, 3, 0, lsl=1)
        asm.ldr_lit(5, 0x06000000)
        asm.add_reg(5, 5, 3)
        asm.mov_imm(6, 12)
        asm.label("draw_row")
        asm.mov_imm(7, 0)
        asm.label("draw_col")
        asm.strh_reg(2, 5, 7)
        asm.add_imm(7, 7, 2)
        asm.cmp_imm(7, 24)
        asm.b("draw_col", COND_LT)
        asm.add_imm(5, 5, 240)
        asm.add_imm(5, 5, 240)
        asm.sub_imm(6, 6, 1)
        asm.cmp_imm(6, 0)
        asm.b("draw_row", COND_NE)
        asm.pop([4, 5, 6, 7, 14])
        asm.bx(14)

        asm.label("draw_6x6")
        asm.push([4, 5, 6, 7, 14])
        asm.mov_imm(4, 0)
        asm.add_reg(4, 4, 1, lsl=9)
        asm.mov_imm(5, 0)
        asm.add_reg(5, 5, 1, lsl=5)
        asm.sub_reg(3, 4, 5)
        asm.add_reg(3, 3, 0, lsl=1)
        asm.ldr_lit(5, 0x06000000)
        asm.add_reg(5, 5, 3)
        asm.mov_imm(6, 6)
        asm.label("d6_row")
        asm.mov_imm(7, 0)
        asm.label("d6_col")
        asm.strh_reg(2, 5, 7)
        asm.add_imm(7, 7, 2)
        asm.cmp_imm(7, 12)
        asm.b("d6_col", COND_LT)
        asm.add_imm(5, 5, 240)
        asm.add_imm(5, 5, 240)
        asm.sub_imm(6, 6, 1)
        asm.cmp_imm(6, 0)
        asm.b("d6_row", COND_NE)
        asm.pop([4, 5, 6, 7, 14])
        asm.bx(14)

        return asm.finalize()

    pass1 = compile_with_bg_addr(0x08001000)
    bg_addr = 0x080000C0 + len(pass1)
    code_bytes = compile_with_bg_addr(bg_addr)
    assert len(code_bytes) == len(pass1)

    header = bytearray(192)
    header[0:4] = struct.pack("<I", 0xEA00002E)  # B 0x080000C0
    header[4:160] = NINTENDO_LOGO
    header[0xA0:0xAC] = b"GBASTUDIO3D "
    header[0xAC:0xB0] = b"AGBS"
    header[0xB0:0xB2] = b"01"
    header[0xB2] = 0x96
    chk = 0
    for b in header[0xA0:0xBD]:
        chk = (chk + b) & 0xFF
    header[0xBD] = (-(chk + 0x19)) & 0xFF

    rom = bytes(header) + code_bytes + bg_bytes
    # Pad to 128 KB (multiple of 32 KB)
    pad_len = ((len(rom) + 32767) // 32768) * 32768 - len(rom)
    rom += b"\xFF" * pad_len

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    OUT_PATH.write_bytes(rom)
    print(f"[gen_calibration_rom] Generated {OUT_PATH} ({len(rom)} bytes, code={len(code_bytes)}B, bg_addr=0x{bg_addr:08X})")


if __name__ == "__main__":
    generate_clean()
