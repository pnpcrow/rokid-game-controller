#!/usr/bin/env python3
"""Generate crisp high-contrast monochrome HUD icons for Rokid Glasses."""
import os
import struct
import zlib

SIZE = 192
FG = (0, 255, 102, 255)   # High-contrast Rokid HUD green
BG = (0, 0, 0, 255)       # Pure black (transparent/off on Micro-LED)
RING = (0, 255, 102, 255)


def write_png(path, width, height, pixels):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        row_start = y * width
        for x in range(width):
            raw.extend(pixels[row_start + x])

    def chunk(tag, data):
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )
    with open(path, "wb") as f:
        f.write(png)


def new_canvas():
    return [BG] * (SIZE * SIZE)


def draw_circle(px, cx, cy, r, color, stroke=0):
    r2 = r * r
    inner2 = (r - stroke) ** 2 if stroke > 0 else -1
    for y in range(max(0, int(cy - r - 1)), min(SIZE, int(cy + r + 2))):
        for x in range(max(0, int(cx - r - 1)), min(SIZE, int(cx + r + 2))):
            d2 = (x - cx) ** 2 + (y - cy) ** 2
            if d2 <= r2 and (stroke == 0 or d2 >= inner2):
                px[y * SIZE + x] = color


def draw_round_rect(px, x0, y0, x1, y1, rad, color):
    for y in range(max(0, y0), min(SIZE, y1)):
        for x in range(max(0, x0), min(SIZE, x1)):
            dx = 0
            if x < x0 + rad:
                dx = (x0 + rad) - x
            elif x > x1 - rad - 1:
                dx = x - (x1 - rad - 1)
            dy = 0
            if y < y0 + rad:
                dy = (y0 + rad) - y
            elif y > y1 - rad - 1:
                dy = y - (y1 - rad - 1)
            if dx * dx + dy * dy <= rad * rad:
                px[y * SIZE + x] = color


def draw_triangle(px, p1, p2, p3, color):
    xs = [p1[0], p2[0], p3[0]]
    ys = [p1[1], p2[1], p3[1]]

    def sign(a, b, c):
        return (a[0] - c[0]) * (b[1] - c[1]) - (b[0] - c[0]) * (a[1] - c[1])

    for y in range(max(0, int(min(ys))), min(SIZE, int(max(ys)) + 1)):
        for x in range(max(0, int(min(xs))), min(SIZE, int(max(xs)) + 1)):
            pt = (x, y)
            d1 = sign(pt, p1, p2)
            d2 = sign(pt, p2, p3)
            d3 = sign(pt, p3, p1)
            has_neg = (d1 < 0) or (d2 < 0) or (d3 < 0)
            has_pos = (d1 > 0) or (d2 > 0) or (d3 > 0)
            if not (has_neg and has_pos):
                px[y * SIZE + x] = color


def make_photo_icon():
    px = new_canvas()
    draw_circle(px, 96, 96, 88, RING, stroke=8)
    draw_round_rect(px, 70, 50, 122, 72, 10, FG)
    draw_round_rect(px, 40, 66, 152, 138, 16, FG)
    draw_circle(px, 96, 102, 24, BG)
    draw_circle(px, 96, 102, 13, FG)
    draw_circle(px, 134, 80, 6, BG)
    return px


def make_video_icon():
    px = new_canvas()
    draw_circle(px, 96, 96, 88, RING, stroke=8)
    draw_round_rect(px, 38, 64, 124, 128, 14, FG)
    draw_triangle(px, (118, 96), (156, 68), (156, 124), FG)
    draw_circle(px, 80, 96, 14, BG)
    draw_circle(px, 80, 96, 7, FG)
    return px


def make_shortcut_icon():
    px = new_canvas()
    draw_circle(px, 96, 96, 88, RING, stroke=8)
    draw_round_rect(px, 38, 66, 154, 126, 26, FG)
    draw_round_rect(px, 56, 91, 86, 101, 2, BG)
    draw_round_rect(px, 66, 81, 76, 111, 2, BG)
    draw_circle(px, 128, 86, 10, BG)
    draw_circle(px, 112, 106, 10, BG)
    return px


def main():
    base = os.path.dirname(os.path.abspath(__file__))
    write_png(os.path.join(base, "photo", "res", "mipmap-xxxhdpi", "ic_launcher.png"), SIZE, SIZE, make_photo_icon())
    write_png(os.path.join(base, "video", "res", "mipmap-xxxhdpi", "ic_launcher.png"), SIZE, SIZE, make_video_icon())
    write_png(os.path.join(base, "shortcut", "res", "mipmap-xxxhdpi", "ic_launcher.png"), SIZE, SIZE, make_shortcut_icon())
    print("Generated all 3 Rokid HUD launcher icons.")


if __name__ == "__main__":
    main()
