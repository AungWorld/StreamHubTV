#!/usr/bin/env python3
"""Draws the StreamHub TV banner and launcher icons (stdlib only).

Run from the project root:  python3 tools/make_assets.py
"""
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")

BG_TOP = (11, 14, 20)
BG_BOTTOM = (22, 30, 44)
ACCENT = (34, 211, 238)
ACCENT_SOFT = (103, 232, 249)
WHITE = (245, 247, 250)
MUTED = (154, 164, 184)

FONT = {
    "S": ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "M": ["10001", "11011", "10101", "10101", "10001", "10001", "10001"],
    "H": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "U": ["10001", "10001", "10001", "10001", "10001", "10001", "01110"],
    "B": ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    "V": ["10001", "10001", "10001", "10001", "10001", "01010", "00100"],
    " ": ["00000", "00000", "00000", "00000", "00000", "00000", "00000"],
}


class Img:
    def __init__(self, width, height, ss=4):
        self.w = width
        self.h = height
        self.ss = ss
        self.W = width * ss
        self.H = height * ss
        self.px = bytearray(self.W * self.H * 4)

    def _blend(self, x, y, color, a=255):
        if x < 0 or y < 0 or x >= self.W or y >= self.H or a <= 0:
            return
        i = (y * self.W + x) * 4
        if a >= 255:
            self.px[i:i + 4] = bytes((color[0], color[1], color[2], 255))
            return
        inv = 255 - a
        p = self.px
        p[i] = (color[0] * a + p[i] * inv) // 255
        p[i + 1] = (color[1] * a + p[i + 1] * inv) // 255
        p[i + 2] = (color[2] * a + p[i + 2] * inv) // 255
        p[i + 3] = min(255, (255 * a + p[i + 3] * inv) // 255)

    def rect(self, x, y, w, h, color):
        s = self.ss
        x0, y0 = int(x * s), int(y * s)
        x1, y1 = int((x + w) * s), int((y + h) * s)
        for py in range(max(0, y0), min(self.H, y1)):
            for px in range(max(0, x0), min(self.W, x1)):
                self._blend(px, py, color)

    def vgrad(self, color_top, color_bottom):
        for y in range(self.H):
            t = y / max(1, self.H - 1)
            c = tuple(int(color_top[i] + (color_bottom[i] - color_top[i]) * t) for i in range(3))
            for x in range(self.W):
                self._blend(x, y, c)

    def circle(self, cx, cy, r, color):
        s = self.ss
        ccx, ccy, rr = cx * s, cy * s, r * s
        for py in range(int(ccy - rr), int(ccy + rr) + 1):
            if py < 0 or py >= self.H:
                continue
            for px in range(int(ccx - rr), int(ccx + rr) + 1):
                if 0 <= px < self.W and (px - ccx) ** 2 + (py - ccy) ** 2 <= rr * rr:
                    self._blend(px, py, color)

    def triangle(self, p1, p2, p3, color):
        s = self.ss
        pts = [(p1[0] * s, p1[1] * s), (p2[0] * s, p2[1] * s), (p3[0] * s, p3[1] * s)]
        minx = int(min(p[0] for p in pts))
        maxx = int(max(p[0] for p in pts)) + 1
        miny = int(min(p[1] for p in pts))
        maxy = int(max(p[1] for p in pts)) + 1

        def sign(a, b, c):
            return (a[0] - c[0]) * (b[1] - c[1]) - (b[0] - c[0]) * (a[1] - c[1])

        for py in range(max(0, miny), min(self.H, maxy)):
            for px in range(max(0, minx), min(self.W, maxx)):
                p = (px, py)
                d1, d2, d3 = sign(p, pts[0], pts[1]), sign(p, pts[1], pts[2]), sign(p, pts[2], pts[0])
                neg = d1 < 0 or d2 < 0 or d3 < 0
                pos = d1 > 0 or d2 > 0 or d3 > 0
                if not (neg and pos):
                    self._blend(px, py, color)

    @staticmethod
    def text_width(text, scale, spacing=1):
        return len(text) * 5 * scale + (len(text) - 1) * spacing * scale

    def text(self, text, x, y, scale, color):
        cx = x
        for ch in text:
            glyph = FONT[ch]
            for row in range(7):
                for col in range(5):
                    if glyph[row][col] == "1":
                        self.rect(cx + col * scale, y + row * scale, scale, scale, color)
            cx += (5 + 1) * scale

    def downsample(self):
        """Area-average the supersampled buffer down to w x h."""
        out_w, out_h = self.w, self.h
        data = bytearray(out_w * out_h * 4)
        for oy in range(out_h):
            sy0 = oy * self.H // out_h
            sy1 = max(sy0 + 1, (oy + 1) * self.H // out_h)
            for ox in range(out_w):
                sx0 = ox * self.W // out_w
                sx1 = max(sx0 + 1, (ox + 1) * self.W // out_w)
                r = g = b = a = n = 0
                for yy in range(sy0, sy1):
                    base = yy * self.W
                    for xx in range(sx0, sx1):
                        i = (base + xx) * 4
                        r += self.px[i]
                        g += self.px[i + 1]
                        b += self.px[i + 2]
                        a += self.px[i + 3]
                        n += 1
                j = (oy * out_w + ox) * 4
                data[j] = r // n
                data[j + 1] = g // n
                data[j + 2] = b // n
                data[j + 3] = a // n
        return bytes(data), out_w, out_h

    def save(self, path):
        data, w, h = self.downsample()
        _write_png(path, w, h, data)
        print("wrote", os.path.relpath(path, ROOT), f"{w}x{h}")


def _write_png(path, w, h, rgba):
    raw = bytearray()
    stride = w * 4
    for y in range(h):
        raw.append(0)
        raw.extend(rgba[y * stride:(y + 1) * stride])

    def chunk(tag, payload):
        return (struct.pack(">I", len(payload)) + tag + payload +
                struct.pack(">I", zlib.crc32(tag + payload) & 0xFFFFFFFF))

    png = (b"\x89PNG\r\n\x1a\n" +
           chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) +
           chunk(b"IDAT", zlib.compress(bytes(raw), 9)) +
           chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)


def banner():
    img = Img(640, 360, ss=3)
    img.vgrad(BG_TOP, BG_BOTTOM)

    # Logo mark: accent circle + dark play triangle.
    img.circle(112, 180, 54, (18, 25, 38))
    img.circle(112, 180, 46, ACCENT)
    img.triangle((95, 154), (95, 206), (137, 180), BG_TOP)

    scale = 11
    img.text("STREAM", 196, 106, scale, WHITE)
    x = 196
    img.text("HUB", x, 194, scale, ACCENT)
    hub = Img.text_width("HUB", scale) + scale
    img.text("TV", x + hub, 194, scale, MUTED)

    img.rect(198, 292, 322, 4, ACCENT_SOFT)
    img.save(os.path.join(RES, "drawable-xhdpi", "tv_banner.png"))


def icons():
    sizes = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    for folder, size in sizes.items():
        img = Img(size, size, ss=4)
        img.vgrad(BG_TOP, BG_BOTTOM)
        img.circle(size * 0.5, size * 0.5, size * 0.33, ACCENT)
        img.triangle(
            (size * 0.42, size * 0.34),
            (size * 0.42, size * 0.66),
            (size * 0.66, size * 0.5),
            BG_TOP,
        )
        img.save(os.path.join(RES, folder, "ic_launcher.png"))


if __name__ == "__main__":
    banner()
    icons()
