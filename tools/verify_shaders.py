#!/usr/bin/env python3
"""
使用 NDK glslc 对全部 GLSL ES 3.00 Shader 进行严格语法/类型静态编译校验。
注：为配合 glslc 的 OpenGL SPIR-V 前端规则，校验副本会临时替换版本头并为 in/out/uniform 补全 layout(location)，
原文件保持 #version 300 es 以兼容全平台 Android OpenGL ES 3.0 设备。
"""
import os
import re
import shutil
import subprocess
import tempfile
from pathlib import Path


def _resolve_glslc() -> Path:
    env_bin = os.environ.get("GLSLC_BIN")
    if env_bin:
        return Path(env_bin)
    ndk_home = os.environ.get("ANDROID_NDK_HOME") or os.environ.get("ANDROID_NDK_ROOT")
    if ndk_home:
        hits = sorted(Path(ndk_home).glob("shader-tools/*/glslc*"))
        if hits:
            return hits[0]
    found = shutil.which("glslc")
    return Path(found) if found else Path("glslc")


GLSLC = _resolve_glslc()
SHADER_DIR = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "shaders"


def instrument_for_glslc(src: str) -> str:
    lines = []
    in_loc = 0
    out_loc = 0
    loc = 10
    for line in src.splitlines():
        s = line.strip()
        if s == "#version 300 es":
            lines.append("#version 450 core")
        elif s.startswith("in "):
            lines.append(f"layout(location = {in_loc}) {line}")
            in_loc += 1
        elif s.startswith("out "):
            lines.append(f"layout(location = {out_loc}) {line}")
            out_loc += 1
        elif s.startswith("uniform ") and "sampler2D" not in s:
            lines.append(f"layout(location = {loc}) {line}")
            arr_m = re.search(r"\[(\d+)\]", s)
            arr_len = int(arr_m.group(1)) if arr_m else 1
            loc += (4 if ("mat4" in s or "mat3" in s) else 1) * arr_len
        elif s.startswith("uniform sampler2D"):
            lines.append(f"layout(binding = {loc}) {line}")
            loc += 1
        else:
            lines.append(line)
    return "\n".join(lines) + "\n"


def check_es300_rules(path: Path, src: str):
    """Enforce GLSL ES 3.00 interface rules (location on vert out / frag in is ES 3.10+ only)."""
    for idx, line in enumerate(src.splitlines(), start=1):
        s = line.strip()
        if path.suffix == ".vert" and re.search(r"layout\([^)]*\blocation\b[^)]*\)\s+out\b", s):
            print(f"[FAIL] {path.name}:{idx}: GLSL ES 3.00 forbids layout(location=...) on vertex out: {s}")
            raise SystemExit(1)
        if path.suffix == ".frag" and re.search(r"layout\([^)]*\blocation\b[^)]*\)\s+in\b", s):
            print(f"[FAIL] {path.name}:{idx}: GLSL ES 3.00 forbids layout(location=...) on fragment in: {s}")
            raise SystemExit(1)


def main():
    assert GLSLC.exists(), f"Missing glslc at {GLSLC}"
    shaders = sorted(
        p for p in list(SHADER_DIR.glob("*.vert")) + list(SHADER_DIR.glob("*.frag"))
        if not p.name.startswith("._")
    )
    assert len(shaders) == 19, f"Expected 19 shaders, found {len(shaders)}"

    with tempfile.TemporaryDirectory() as tmp:
        for p in shaders:
            raw_src = p.read_text(encoding="utf-8")
            check_es300_rules(p, raw_src)
            stage = "vert" if p.suffix == ".vert" else "frag"
            tmp_src = Path(tmp) / p.name
            tmp_spv = Path(tmp) / (p.name + ".spv")
            tmp_src.write_text(instrument_for_glslc(raw_src), encoding="utf-8")
            res = subprocess.run(
                [str(GLSLC), "--target-env=opengl", f"-fshader-stage={stage}", str(tmp_src), "-o", str(tmp_spv)],
                capture_output=True, text=True
            )
            if res.returncode != 0:
                print(f"[FAIL] {p.name}:\n{res.stderr}")
                raise SystemExit(1)
            print(f"[OK] {p.name}")

    print("[verify_shaders] All 19 GLSL ES 3.00 shaders passed strict compilation check (0 errors).")


if __name__ == "__main__":
    main()
