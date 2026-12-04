#!/usr/bin/env python3
"""
Post-process Meadow Minesweeper storybook backdrops, full-bleed tiles, and #FF00FF chroma-keyed sprites:
- Backdrops -> 576x1024 RGB PNGs with gentle luminance polish
- Full-bleed square tiles -> 128x128 RGB PNGs with subtle 2px tactile bevel
- Isolated sprites -> Corner BFS alpha-cut + interior cutout + 2px despill + aspect-preserving PNG
- Contact sheet -> Dark checkerboard composite in artifact scratch dir for visual QA
"""

from __future__ import annotations

import glob
import math
import os
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/6ef5dc01-8ec7-480f-b963-22ce87f27899"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
CONTACT_PATH = os.path.join(ART_DIR, "scratch", "sprite_contact_sheet.png")

BACKDROPS = {
    "bg_meadow_day": (576, 1024, 0.94),
    "bg_meadow_twilight": (576, 1024, 0.84),
}

FULL_TILES = [
    "tile_grass_hidden_a",
    "tile_grass_hidden_b",
    "tile_soil_revealed",
]

SPRITES = {
    "flower_daisy": 96,
    "flower_tulip": 96,
    "flower_lavender": 96,
    "flower_buttercup": 96,
    "marker_flower_flag": 112,
    "bee_sleeping": 112,
    "bee_startled": 112,
    "bee_honey_sealed": 112,
    "icon_honey_jar": 96,
    "icon_firefly": 96,
    "icon_fit_view": 96,
    "particle_petal": 32,
    "particle_sparkle": 32,
}


def find_latest(name: str) -> str:
    matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.jpg")))
    if not matches:
        matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.png")))
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name} in {ART_DIR}")
    return matches[-1]


def process_backdrop(name: str, w_out: int, h_out: int, brightness: float) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    src_w, src_h = img.size
    target_ratio = w_out / float(h_out)
    src_ratio = src_w / float(src_h)
    if src_ratio > target_ratio:
        crop_w = int(round(src_h * target_ratio))
        left = (src_w - crop_w) // 2
        img = img.crop((left, 0, left + crop_w, src_h))
    else:
        crop_h = int(round(src_w / target_ratio))
        top = (src_h - crop_h) // 2
        img = img.crop((0, top, src_w, top + crop_h))

    img = img.resize((w_out, h_out), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(brightness)

    arr = np.array(img, dtype=np.float32)
    yy, xx = np.mgrid[0:h_out, 0:w_out]
    nx = (xx / w_out - 0.5) * 2.0
    ny = (yy / h_out - 0.5) * 2.0
    vig = np.clip(1.0 - 0.18 * (nx * nx * 0.5 + ny * ny * 0.5), 0.72, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def process_full_tile(name: str, size: int = 128) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    w, h = img.size
    side = min(w, h)
    left = (w - side) // 2
    top = (h - side) // 2
    img = img.crop((left, top, left + side, top + side))
    img = img.resize((size, size), Image.Resampling.LANCZOS)

    arr = np.array(img, dtype=np.float32)
    # Subtle 2px inner bevel so adjacent board cells read cleanly
    arr[:2, :, :] = np.clip(arr[:2, :, :] * 1.07, 0, 255)
    arr[:, :2, :] = np.clip(arr[:, :2, :] * 1.05, 0, 255)
    arr[-2:, :, :] = np.clip(arr[-2:, :, :] * 0.86, 0, 255)
    arr[:, -2:, :] = np.clip(arr[:, -2:, :] * 0.88, 0, 255)

    out = Image.fromarray(arr.astype(np.uint8), mode="RGB")
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(name: str, target_size: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    cropped = Image.fromarray(arr, mode="RGBA")
    bbox = cropped.getbbox()
    if bbox:
        cropped = cropped.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))

    # Fit inside a square target_size x target_size canvas preserving aspect ratio
    pad = max(2, target_size // 16)
    avail = max(8, target_size - 2 * pad)
    cw, ch = cropped.size
    if cw > 0 and ch > 0:
        scale = min(avail / float(cw), avail / float(ch))
        nw = max(1, int(round(cw * scale)))
        nh = max(1, int(round(ch * scale)))
        resized = cropped.resize((nw, nh), Image.Resampling.LANCZOS)
    else:
        resized = cropped

    canvas = Image.new("RGBA", (target_size, target_size), (0, 0, 0, 0))
    canvas.paste(resized, ((target_size - resized.width) // 2, (target_size - resized.height) // 2), resized)
    canvas.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return canvas


def build_contact_sheet(items: list[tuple[str, Image.Image]]) -> None:
    os.makedirs(os.path.dirname(CONTACT_PATH), exist_ok=True)
    cols = 4
    cell_w, cell_h = 220, 220
    rows = (len(items) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * cell_w, rows * cell_h), (24, 24, 28))
    draw = ImageDraw.Draw(sheet)

    for idx, (label, img) in enumerate(items):
        col = idx % cols
        row = idx // cols
        x0 = col * cell_w
        y0 = row * cell_h

        # Dark checkerboard
        sq = 16
        for cy in range(y0 + 12, y0 + cell_h - 32, sq):
            for cx in range(x0 + 12, x0 + cell_w - 12, sq):
                c = (28, 22, 24) if ((cx // sq + cy // sq) % 2 == 0) else (44, 34, 36)
                draw.rectangle([cx, cy, min(cx + sq, x0 + cell_w - 12), min(cy + sq, y0 + cell_h - 32)], fill=c)

        thumb = img.convert("RGBA")
        scale = min(156.0 / thumb.width, 156.0 / thumb.height)
        tw = max(1, int(round(thumb.width * scale)))
        th = max(1, int(round(thumb.height * scale)))
        thumb = thumb.resize((tw, th), Image.Resampling.LANCZOS)
        px = x0 + (cell_w - tw) // 2
        py = y0 + 12 + (164 - th) // 2
        sheet.paste(thumb, (px, py), thumb)
        draw.text((x0 + 14, y0 + cell_h - 24), label, fill=(235, 235, 245))

    sheet.save(CONTACT_PATH, optimize=True)


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    items: list[tuple[str, Image.Image]] = []

    for name, (bw, bh, bright) in BACKDROPS.items():
        items.append((name, process_backdrop(name, bw, bh, bright)))

    for name in FULL_TILES:
        items.append((name, process_full_tile(name, 128)))

    for name, sz in SPRITES.items():
        items.append((name, process_sprite(name, sz)))

    build_contact_sheet(items)
    print(f"Processed {len(items)} sprites/backdrops into {OUT_DIR}")
    print(f"Contact sheet written to {CONTACT_PATH}")


if __name__ == "__main__":
    main()
