#!/usr/bin/env python3
"""
验证离线 GBA 目录数据库与 WebP .pak 资产包的完整性、解码能力与规模指标。
"""
import io
import sqlite3
import zipfile
from pathlib import Path
from PIL import Image

ASSETS_DIR = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets"
DB_PATH = ASSETS_DIR / "db" / "gba_catalog.db"
COVERS_PAK = ASSETS_DIR / "media" / "covers.pak"
SNAPS_PAK = ASSETS_DIR / "media" / "snaps.pak"
CAL_ROM = ASSETS_DIR / "roms" / "calibration_test.gba"


def main():
    assert DB_PATH.exists(), f"Missing {DB_PATH}"
    assert COVERS_PAK.exists(), f"Missing {COVERS_PAK}"
    assert SNAPS_PAK.exists(), f"Missing {SNAPS_PAK}"
    assert CAL_ROM.exists(), f"Missing {CAL_ROM}"

    conn = sqlite3.connect(str(DB_PATH))
    cur = conn.cursor()
    games_cnt = cur.execute("SELECT COUNT(*) FROM games").fetchone()[0]
    hacks_cnt = cur.execute("SELECT COUNT(*) FROM hacks").fetchone()[0]
    cg_cnt = cur.execute("SELECT COUNT(*) FROM cheat_groups").fetchone()[0]
    cheats_cnt = cur.execute("SELECT COUNT(*) FROM cheats").fetchone()[0]
    zh_cnt = cur.execute("SELECT COUNT(*) FROM games WHERE zh_title != ''").fetchone()[0]
    dev_cnt = cur.execute("SELECT COUNT(*) FROM games WHERE developer != ''").fetchone()[0]
    genre_cnt = cur.execute("SELECT COUNT(*) FROM games WHERE genre != ''").fetchone()[0]
    year_cnt = cur.execute("SELECT COUNT(*) FROM games WHERE release_year != ''").fetchone()[0]
    conn.close()

    print(
        f"[verify] DB counts: games={games_cnt}, zh_mapped={zh_cnt}, "
        f"dev={dev_cnt}, genre={genre_cnt}, year={year_cnt}, "
        f"hacks={hacks_cnt}, cheat_groups={cg_cnt}, cheats={cheats_cnt}"
    )
    assert games_cnt >= 2500, f"Too few games: {games_cnt}"
    assert dev_cnt >= 1200, f"Too few developer records: {dev_cnt}"
    assert genre_cnt >= 1500, f"Too few genre records: {genre_cnt}"
    assert year_cnt >= 1500, f"Too few release_year records: {year_cnt}"
    assert hacks_cnt >= 50, f"Too few hacks: {hacks_cnt}"
    assert cheats_cnt >= 5000, f"Too few cheats: {cheats_cnt}"

    for pak_path, min_items in [(COVERS_PAK, 1500), (SNAPS_PAK, 1500)]:
        with zipfile.ZipFile(pak_path, "r") as zf:
            names = zf.namelist()
            print(f"[verify] {pak_path.name}: {len(names)} entries, {pak_path.stat().st_size / (1024*1024):.2f} MB")
            assert len(names) >= min_items, f"Too few entries in {pak_path.name}: {len(names)}"
            # Sample check decoding first, middle, and last WebP
            for sample_name in [names[0], names[len(names)//2], names[-1]]:
                info = zf.getinfo(sample_name)
                assert info.compress_type == zipfile.ZIP_STORED, f"{sample_name} must be ZIP_STORED"
                data = zf.read(sample_name)
                with Image.open(io.BytesIO(data)) as im:
                    im.verify()

    print("[verify] ALL OFFLINE ASSETS VERIFIED SUCCESSFULLY!")


if __name__ == "__main__":
    main()
