#!/usr/bin/env python3
"""
从 Libretro buildbot 下载官方 Android arm64-v8a 与 armeabi-v7a GBA 核心：
- mGBA (主力高兼容)
- gpSP (轻量高速)
- VBA-M (备选)
按 Android jniLibs 规范重命名为 lib<core>_libretro_android.so 并使用 NDK llvm-readelf 校验。
"""
import os
import shutil
import subprocess
import urllib.request
import zipfile
from pathlib import Path

WORKSPACE = Path(__file__).resolve().parent.parent
SOURCES_DIR = Path(os.environ.get("GBA_SOURCES_ROOT", str(WORKSPACE.parent / "sources"))) / "cores"
JNILIBS_DIR = WORKSPACE / "app" / "src" / "main" / "jniLibs"

ABIS = ["arm64-v8a", "armeabi-v7a"]
CORES = ["mgba", "gpsp", "vbam"]
BASE_URL = "https://buildbot.libretro.com/nightly/android/latest"


def _resolve_readelf() -> Path:
    ndk_home = os.environ.get("ANDROID_NDK_HOME") or os.environ.get("ANDROID_NDK_ROOT")
    if ndk_home:
        hits = sorted(Path(ndk_home).glob("toolchains/llvm/prebuilt/*/bin/llvm-readelf*"))
        if hits:
            return hits[0]
    found = shutil.which("llvm-readelf") or shutil.which("readelf")
    return Path(found) if found else Path("llvm-readelf")


READELF = _resolve_readelf()


def download_and_extract():
    SOURCES_DIR.mkdir(parents=True, exist_ok=True)
    for abi in ABIS:
        abi_dir = JNILIBS_DIR / abi
        abi_dir.mkdir(parents=True, exist_ok=True)
        for core in CORES:
            zip_name = f"{core}_libretro_android.so.zip"
            url = f"{BASE_URL}/{abi}/{zip_name}"
            zip_path = SOURCES_DIR / f"{abi}_{zip_name}"
            target_so = abi_dir / f"lib{core}_libretro_android.so"

            print(f"[fetch_cores] Downloading {url} ...")
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=60) as resp, open(zip_path, "wb") as f:
                f.write(resp.read())

            with zipfile.ZipFile(zip_path, "r") as zf:
                so_members = [m for m in zf.namelist() if m.endswith(".so")]
                if not so_members:
                    raise RuntimeError(f"No .so found in {zip_path}")
                data = zf.read(so_members[0])
                with open(target_so, "wb") as out:
                    out.write(data)
            os.chmod(target_so, 0o755)
            print(f"[fetch_cores] Installed {target_so} ({len(data)} bytes)")

            if READELF.exists():
                res = subprocess.run([str(READELF), "-d", str(target_so)], capture_output=True, text=True)
                needed = [line.strip() for line in res.stdout.splitlines() if "NEEDED" in line]
                print(f"  -> {abi}/{target_so.name} deps: {', '.join(needed)}")
                for n in needed:
                    if not any(syslib in n for syslib in ["libc.so", "libm.so", "libdl.so", "libz.so", "liblog.so", "libstdc++.so", "libc++_shared.so", "libandroid.so"]):
                        print(f"  [WARN] Non-standard dependency: {n}")


if __name__ == "__main__":
    download_and_extract()
    print("[fetch_cores] All 6 core libraries fetched successfully.")
