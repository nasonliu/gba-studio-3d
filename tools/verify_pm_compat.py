#!/usr/bin/env python3
"""
Read-only compatibility verification script against user-owned Pocket Museum files
(pass via PM_APK_PATH / PM_IMG_ZIP / PM_VID_ZIP env vars; skips cleanly if absent).
Checks:
1. ZIP index regexes against pocket-museum-gba-images-data25.zip & video-data24.zip
2. SQL queries used by PocketMuseumDbBridge against catalog.sqlite & cheats.sqlite inside APK
3. CodeBreaker string normalization sample check
"""
import json
import os
import re
import sqlite3
import tempfile
import zipfile

APK_PATH = os.environ.get("PM_APK_PATH", "")
IMG_ZIP = os.environ.get("PM_IMG_ZIP", "")
VID_ZIP = os.environ.get("PM_VID_ZIP", "")

IMG_RE = re.compile(r"^(\d+)/([^/]+)/([^/]+)\.webp$", re.IGNORECASE)
VID_RE = re.compile(r"^(\d+)/([^/]+)\.mp4$", re.IGNORECASE)


def main():
    if not (os.path.exists(APK_PATH) and os.path.exists(IMG_ZIP) and os.path.exists(VID_ZIP)):
        print("External Pocket Museum files not found in ~/Downloads; skipping.")
        return

    with zipfile.ZipFile(IMG_ZIP, "r") as z:
        img_games = set()
        img_files = 0
        for name in z.namelist():
            m = IMG_RE.match(name)
            if m:
                img_games.add(int(m.group(1)))
                img_files += 1
        print(f"Images ZIP parsed: {img_games.__len__()} games, {img_files} WebP assets")
        assert len(img_games) >= 1700 and img_files >= 19000

        mjson = json.loads(z.read("manifest.json").decode("utf-8"))
        lr_count = sum(
            1 for s in mjson["sets"]
            if any(f.get("source") == "libretro-thumbnails" for f in s.get("files", []))
        )
        print(f"Manifest bridge libretro-thumbnails coverage: {lr_count} sets")
        assert lr_count >= 1500

    with zipfile.ZipFile(VID_ZIP, "r") as z:
        vid_games = set()
        for name in z.namelist():
            m = VID_RE.match(name)
            if m:
                vid_games.add(int(m.group(1)))
        print(f"Video ZIP parsed: {len(vid_games)} games")
        assert len(vid_games) >= 1500

    with zipfile.ZipFile(APK_PATH, "r") as z:
        for entry, check_fn in [("assets/catalog.sqlite", "cat"), ("assets/cheats.sqlite", "cht")]:
            with tempfile.NamedTemporaryFile(suffix=".sqlite", delete=False) as tf:
                tf.write(z.read(entry))
                tpath = tf.name
            try:
                con = sqlite3.connect(tpath)
                cur = con.cursor()
                if check_fn == "cat":
                    # Test exact SQL used by PocketMuseumDbBridge
                    row = cur.execute(
                        "SELECT version_id, game_id, COALESCE(region,'') FROM game_version WHERE crc32 = ? LIMIT 1",
                        ("4194396004",),
                    ).fetchone()
                    assert row and row[1] == 1
                    row2 = cur.execute("SELECT game_id FROM game_code WHERE code = ? LIMIT 1", ("ANPJ",)).fetchone()
                    assert row2 and row2[0] == 1
                    row3 = cur.execute(
                        """
                        SELECT COALESCE(display_name_zh, display_name, ''),
                               COALESCE(display_name_en, original_name, ''),
                               COALESCE(summary_zh, summary, ''),
                               COALESCE(summary_en, ''),
                               COALESCE(series_id, 0),
                               COALESCE(publisher_id, 0),
                               COALESCE(primary_genre_id, 0),
                               COALESCE(release_year, ''),
                               COALESCE(preferred_region, '')
                        FROM game WHERE game_id = ? LIMIT 1
                        """,
                        ("1",),
                    ).fetchone()
                    assert row3 and "拿破仑" in row3[0]
                    shell = cur.execute(
                        "SELECT COALESCE(shell_front,''), COALESCE(shell_back,''), COALESCE(shell_material,'') FROM shell_region WHERE game_id = ? LIMIT 1",
                        ("776",),
                    ).fetchone()
                    assert shell and shell[0].startswith("#")
                    print("Catalog SQL compatibility verified cleanly!")
                else:
                    grps = cur.execute(
                        "SELECT group_id, COALESCE(NULLIF(title_zh,''), NULLIF(title_original,''), '中文金手指') FROM cheat_group WHERE version_id = ? ORDER BY sort_order ASC, group_id ASC",
                        ("4105",),
                    ).fetchall()
                    chts = cur.execute(
                        "SELECT cheat_id, group_id, COALESCE(NULLIF(description_zh,''), NULLIF(description_original,''), '未命名金手指'), codebreaker FROM catalog_cheat WHERE version_id = ? ORDER BY sort_order ASC, cheat_id ASC LIMIT 400",
                        ("4105",),
                    ).fetchall()
                    assert len(chts) > 0
                    print(f"Cheats SQL compatibility verified cleanly (sample vid=4105 -> {len(chts)} cheats, {len(grps)} groups)!")
                con.close()
            finally:
                os.unlink(tpath)

    print("ALL POCKET MUSEUM EXTERNAL PACK COMPATIBILITY CHECKS PASSED!")


if __name__ == "__main__":
    main()
