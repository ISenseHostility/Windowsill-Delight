"""Draws the animated pixel art of Windowsill Delight. Needs Pillow: python3 branding/draw.py"""
import math
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).parent
ICON = OUT.parent / "shared/src/main/resources/windowsilldelight.png"
FRAMES = 60
FRAME_MS = 90

COLORS = {
    "K": "#3b1c16", "O": "#e8762c", "L": "#f89c4a", "D": "#b8501e", "E": "#5a2a22", "W": "#fff4e2", "w": "#e9cfae",
    "B": "#23131a", "R": "#c8323a", "r": "#8f1f33", "P": "#ef6a5c", "C": "#e9a94c", "c": "#c47a2c", "Y": "#ffd67a",
    "T": "#8a9bb0", "t": "#5c6a83", "S": "#c9d6e2", "G": "#4f8f3a", "g": "#2f6334", "H": "#83b84a", "N": "#7a4a2a", "n": "#5a321f",
    "V": "#f7c6cf", "Q": "#9a6bd0", "M": "#a9693a",
}


def rgb(value, alpha=255):
    value = COLORS.get(value, value).lstrip("#")
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def mix(a, b, amount):
    return tuple(round(x + (y - x) * amount) for x, y in zip(rgb(a)[:3], rgb(b)[:3])) + (255,)


class Canvas:
    def __init__(self, width, height, fill=None):
        self.image = Image.new("RGBA", (width, height), fill or (0, 0, 0, 0))

    def dot(self, x, y, color):
        x, y = int(x), int(y)
        if 0 <= x < self.image.width and 0 <= y < self.image.height:
            color = color if isinstance(color, tuple) else rgb(color)
            if color[3] < 255:
                under = self.image.getpixel((x, y))
                part = color[3] / 255
                color = tuple(round(u + (c - u) * part) for u, c in zip(under[:3], color[:3])) + (max(under[3], color[3]),)
            self.image.putpixel((x, y), color)

    def box(self, x, y, width, height, color):
        for yy in range(y, y + height):
            for xx in range(x, x + width):
                self.dot(xx, yy, color)

    def sprite(self, rows, x, y, mirror=False, bottom=None):
        """Draws rows of letters. Nothing is drawn from the line at bottom downwards."""
        for dy, row in enumerate(rows):
            if bottom is not None and y + dy >= bottom:
                break
            for dx, letter in enumerate(reversed(row) if mirror else row):
                if letter in COLORS:
                    self.dot(x + dx, y + dy, letter)


def mirrored(rows):
    return [row + row[::-1] for row in rows]


FOX = mirrored([
    "..KK........",
    ".KOOK.......",
    ".KOEOK......",
    ".KOEEOK.KKKK",
    ".KOEEOOKOOOL",
    ".KOOOOOOOOLL",
    ".KOOOOOOOOLL",
    "KOOOOOOOOOLL",
    "KOOOOOOOOOOL",
    "KDOOKKOOOOOO",
    "KDOWBBWOOOOO",
    "KDWWBBWWOOOO",
    "KwWWWWWWWOOO",
    ".KwWWWWWWWOO",
    "..KwWWWWWWWB",
    "...KKwWWWWBB",
    ".....KKwWWWB",
    ".......KKKKK",
])
FOX_EYES = [(4, 9), (18, 9)]
PAW = [
    ".KKKK.",
    "KOOOOK",
    "KEEEEK",
    "KEEEEK",
    ".KKKK.",
]
PIE = [
    "..........cccccccc..........",
    "......ccccCYYCYYCCcccc......",
    "...cccCYYRRCCRRCCRRYYCccc...",
    "..cCYYCRPRCYRPRCYRPRCYYCCc..",
    ".cCYCCRRCCYRRCCYRRCCRRCCYCc.",
    "cCYCRPRCYRPRCYRPRCYRPRCYCYCc",
    "cYCYCCRRCCRRCCRRCCRRCCYCYCYc",
    "cCYCYCYCYCYCYCYCYCYCYCYCYCCc",
    ".cCcCcCcCcCcCcCcCcCcCcCcCcc.",
    ".tSTTTTTTTTTTTTTTTTTTTTTTTt.",
    "..tSTTTTTTTTTTTTTTTTTTTTTt..",
    "...tttttttttttttttttttttt...",
]
PIE_CUT = [
    "..........cccccccc..........",
    "......ccccCYYCYYCCcccc......",
    "...cccCYYRRCCRRCCRRYYCccc...",
    "..cCYYCRPRCYRPRCYRPRCYYCCc..",
    ".cCYCCRRCCYRRCCYcrrrrrrcCCc.",
    "cCYCRPRCYRPRCYRPcrRPRRPrctSc",
    "cYCYCCRRCCRRCCRRcrRRPRRrtSSt",
    "cCYCYCYCYCYCYCYCcrRRRRrtSSSt",
    ".cCcCcCcCcCcCcCcCcrrrrtSSSt.",
    ".tSTTTTTTTTTTTTTTTttttTTTTt.",
    "..tSTTTTTTTTTTTTTTTTTTTTTt..",
    "...tttttttttttttttttttttt...",
]
SLICE = [
    "...KKKK...",
    ".KKCYYCKK.",
    "KCYRPRRCYK",
    "KKcRRRRcKK",
    ".KrRPRRrK.",
    "..KKKKKK..",
]
BERRIES = [
    "....KK......",
    "...KgHKKK...",
    "..KKGgKGHK..",
    ".KPRKKPRKK..",
    "KPRRRKRRRrK.",
    "KRRRrKRRRrK.",
    ".KrrKKKrrK..",
    "..KK...KK...",
]

LETTERS = {
    "W": ["XX....XX", "XX....XX", "XX....XX", "XX.XX.XX", "XX.XX.XX", "XX.XX.XX", "XXXXXXXX", "XXXXXXXX", "XXX..XXX", ".X....X."],
    "I": ["XXXX", "XXXX", ".XX.", ".XX.", ".XX.", ".XX.", ".XX.", ".XX.", "XXXX", "XXXX"],
    "N": ["XX...XX", "XXX..XX", "XXXX.XX", "XXXX.XX", "XXXXXXX", "XX.XXXX", "XX.XXXX", "XX..XXX", "XX..XXX", "XX...XX"],
    "D": ["XXXXX..", "XXXXXX.", "XX..XXX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XX..XXX", "XXXXXX.", "XXXXX.."],
    "O": [".XXXXX.", "XXXXXXX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XX...XX", "XXXXXXX", ".XXXXX."],
    "S": [".XXXXX", "XXXXXX", "XX....", "XX....", "XXXXX.", ".XXXXX", "....XX", "....XX", "XXXXXX", "XXXXX."],
    "L": ["XX....", "XX....", "XX....", "XX....", "XX....", "XX....", "XX....", "XX....", "XXXXXX", "XXXXXX"],
    "E": ["XXXXXX", "XXXXXX", "XX....", "XX....", "XXXXX.", "XXXXX.", "XX....", "XX....", "XXXXXX", "XXXXXX"],
    "G": [".XXXXX.", "XXXXXXX", "XX...XX", "XX.....", "XX.XXXX", "XX.XXXX", "XX...XX", "XX...XX", "XXXXXXX", ".XXXXX."],
    "H": ["XX...XX", "XX...XX", "XX...XX", "XX...XX", "XXXXXXX", "XXXXXXX", "XX...XX", "XX...XX", "XX...XX", "XX...XX"],
    "T": ["XXXXXX", "XXXXXX", "..XX..", "..XX..", "..XX..", "..XX..", "..XX..", "..XX..", "..XX..", "..XX.."],
}
SMALL = {
    "A": ["XXX", "X.X", "XXX", "X.X", "X.X"], "F": ["XXX", "X..", "XX.", "X..", "X.."], "R": ["XX.", "X.X", "XX.", "X.X", "X.X"],
    "M": ["X...X", "XX.XX", "X.X.X", "X...X", "X...X"], "E": ["XXX", "X..", "XX.", "X..", "XXX"], "S": ["XXX", "X..", "XXX", "..X", "XXX"],
    "D": ["XX.", "X.X", "X.X", "X.X", "XX."], "L": ["X..", "X..", "X..", "X..", "XXX"], "I": ["X", "X", "X", "X", "X"],
    "G": ["XXX", "X..", "X.X", "X.X", "XXX"], "H": ["X.X", "X.X", "XXX", "X.X", "X.X"], "T": ["XXX", ".X.", ".X.", ".X.", ".X."],
    "O": ["XXX", "X.X", "X.X", "X.X", "XXX"], "N": ["X..X", "XX.X", "X.XX", "X..X", "X..X"], "'": ["X", "X", ".", ".", "."],
    "-": ["..", "..", "XX", "..", ".."], " ": ["..", "..", "..", "..", ".."],
}


def text_pixels(text, font, spacing):
    x = 0
    for letter in text:
        rows = font[letter]
        for dy, row in enumerate(rows):
            for dx, mark in enumerate(row):
                if mark == "X":
                    yield x + dx, dy
        x += len(rows[0]) + spacing


def text_width(text, font, spacing):
    return sum(len(font[letter][0]) + spacing for letter in text) - spacing


def title(canvas, text, x, y, colors, frame, shine_start):
    """Big letters with an outline and a drop shadow, and a shine that runs across them once per loop."""
    pixels = set(text_pixels(text, LETTERS, 2))
    around = {(px + dx, py + dy) for px, py in pixels for dx in (-1, 0, 1) for dy in (-1, 0, 1)}
    for px, py in around:
        for depth in (1, 2):
            canvas.dot(x + px, y + py + depth, "#2a120f")
    for px, py in around:
        canvas.dot(x + px, y + py, "K")
    shine = (frame - shine_start) * 7
    for px, py in pixels:
        color = colors[0] if py < 2 else colors[1] if py < 6 else colors[2]
        if 0 <= shine - px - py < 5 and shine_start <= frame:
            color = "#ffffff"
        canvas.dot(x + px, y + py, color)


def steam(canvas, x, y, frame, height, strength=1.0):
    """Three curls that rise and thin out. Everything repeats after FRAMES frames."""
    for offset, phase in ((-8, 0.0), (0, 0.4), (8, 0.75)):
        for step in range(height):
            age = step / height
            # The gaps between the curls move upwards, so they look like they rise.
            wave = math.sin(2 * math.pi * (step / 15 - 4 * frame / FRAMES + phase))
            if wave < -0.75 + age * 0.9:
                continue
            sway = round(math.sin(2 * math.pi * (step / 14 - 2 * frame / FRAMES + phase)) * (1.2 + 1.6 * age))
            alpha = round(245 * (1 - age) ** 0.8 * strength)
            canvas.dot(x + offset + sway, y - step, rgb("#ffffff", alpha))
            if wave > -0.3 + age:
                canvas.dot(x + offset + sway + 1, y - step, rgb("#fff6ea", round(alpha * 0.85)))


def gingham(x, y):
    """Red and white checks, two pixels each."""
    a, b = (x // 2) % 2, (y // 2) % 2
    return "W" if a and b else "R" if not a and not b else "#e4817f"


def cloth(canvas, x, y, width, drop, frame):
    """The cloth on the sill, with a scalloped hem that moves a little in the wind."""
    canvas.box(x, y, width, 1, "#fffaf0")
    for xx in range(width):
        wind = 1 if math.sin(2 * math.pi * (xx // 8 * 8 / 40 - 2 * frame / FRAMES)) > 0.3 else 0
        hem = drop + (0, 1, 2, 2, 2, 2, 1, 0)[xx % 8] + wind
        for yy in range(1, hem):
            canvas.dot(x + xx, y + yy, gingham(xx, yy))
        canvas.dot(x + xx, y + hem, "#fffaf0")
        canvas.dot(x + xx, y + hem + 1, rgb("#1d0c10", 110))


def planks(canvas, x, y, width, height, seed):
    """The wall of the house."""
    rng = random.Random(seed)
    tones = ["#b98452", "#b27c4b", "#c08b58", "#ab7646"]
    for row in range(0, height, 8):
        tone = tones[(row // 8 * 7 + 1) % 4]
        for yy in range(row, min(row + 8, height)):
            for xx in range(width):
                color = rgb(tone)
                if yy == row:
                    color = mix(tone, "#ffe0a8", 0.3)
                elif yy == row + 7:
                    color = rgb("#6d4227")
                elif yy == row + 6:
                    color = mix(tone, "#6d4227", 0.35)
                canvas.dot(x + xx, y + yy, color)
        for _ in range(width // 14):
            start, length, line = rng.randrange(width), rng.randrange(3, 9), row + rng.randrange(2, 6)
            for xx in range(start, min(start + length, width)):
                if line < height:
                    canvas.dot(x + xx, y + line, mix(tone, "#6d4227", 0.28))
        for seam in range(rng.randrange(10, 50), width, 53):
            for yy in range(row, min(row + 7, height)):
                canvas.dot(x + seam, y + yy, "#6d4227")


def window(canvas, x, y, width, height, frame):
    """A lit kitchen behind a window with a wooden frame. The size does not include the frame."""
    glow = 0.5 + 0.5 * math.sin(2 * math.pi * 2 * frame / FRAMES)
    lamp_x = x + width * 2 // 3
    for yy in range(height):
        for xx in range(width):
            distance = math.hypot(x + xx - lamp_x, (yy - height * 0.3) * 1.2) / width
            level = distance * 1.5 - 0.05 * glow + (0.05 if (xx + yy) % 2 else 0)
            shade = ["#ffe9a6", "#ffd67f", "#fbbb62", "#eb9b4d", "#cf7b42"][max(0, min(4, int(level * 4.6)))]
            canvas.dot(x + xx, y + yy, shade)
    # A shelf with jars and a hanging pan.
    shelf = y + height // 3
    canvas.box(x, shelf, width // 2 - 2, 2, "#8f5230")
    for i, color in enumerate(("#b5523b", "#7d8f45", "#c98a3a", "#a8475a")):
        left = x + 2 + i * 6
        if left + 5 < x + width // 2 - 2:
            canvas.box(left, shelf - 5, 4, 5, color)
            canvas.box(left, shelf - 6, 4, 1, "#7a4630")
            canvas.dot(left, shelf - 4, "#ffdf9c")
    canvas.box(lamp_x, y, 1, 4, "#7a4630")
    canvas.box(lamp_x - 2, y + 4, 5, 1, "#7a4630")
    canvas.box(lamp_x - 2, y + 5, 5, 4, "#fffbe0" if glow > 0.4 else "#fff3c0")
    canvas.box(lamp_x - 2, y + 9, 5, 1, "#7a4630")
    # Curtains.
    for side in (0, 1):
        for yy in range(height):
            reach = max(3, round(width * 0.24 - (yy / height) ** 1.6 * width * 0.15))
            for i in range(reach):
                xx = i if side == 0 else width - 1 - i
                canvas.dot(x + xx, y + yy, "#fff7e8" if i % 4 in (0, 1) else "#ecd3bd" if i % 4 == 2 else "#d9b7a2")
    # Bars and frame.
    canvas.box(x + width // 2 - 1, y, 2, height, "#6b3d26")
    canvas.box(x, y + height // 2, width, 2, "#6b3d26")
    canvas.box(x, y + height // 2, width, 1, "#935a36")
    for i, color in ((3, "#3f2117"), (2, "#935a36"), (1, "#6b3d26")):
        canvas.box(x - i, y - i, width + 2 * i, 1, color)
        canvas.box(x - i, y - i, 1, height + i, color)
        canvas.box(x + width + i - 1, y - i, 1, height + i, color if i != 2 else "#7c4a2c")


def shutter(canvas, x, y, width, height):
    canvas.box(x, y, width, height, "#2d4a3f")
    canvas.box(x + 1, y + 1, width - 2, height - 2, "#5c8f6e")
    canvas.box(x + 1, y + 1, width - 2, 1, "#84b58c")
    for yy in range(y + 4, y + height - 3, 4):
        canvas.box(x + 3, yy, width - 6, 1, "#84b58c")
        canvas.box(x + 3, yy + 1, width - 6, 1, "#3c6652")


def grass(canvas, y, frame, seed):
    """Tufts and flowers along the bottom edge."""
    rng = random.Random(seed)
    width, height = canvas.image.size
    for x in range(width):
        top = y + round(1.3 * math.sin(x / 9) + 0.8 * math.sin(x / 4.1))
        for yy in range(top, height):
            depth = yy - top
            canvas.dot(x, yy, "H" if depth == 0 else "G" if depth < 5 or (x + yy) % 2 and depth < 7 else "g")
    for _ in range(width // 5):
        x, size = rng.randrange(width), rng.randrange(3, 7)
        lean = round(0.9 * math.sin(2 * math.pi * (2 * frame / FRAMES + x / 60)))
        for i in range(size):
            canvas.dot(x + (lean if i > size // 2 else 0), y + 2 - i, "H" if i > size // 2 else "G")
    for _ in range(width // 17):
        x, size, color = rng.randrange(4, width - 4), rng.randrange(4, 8), rng.choice(("V", "Y", "W", "P", "#b79be8"))
        lean = round(0.9 * math.sin(2 * math.pi * (2 * frame / FRAMES + x / 60)))
        for i in range(size):
            canvas.dot(x + (lean if i > 2 else 0), y + 3 - i, "g")
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            canvas.dot(x + lean + dx, y + 2 - size + dy, color)
        canvas.dot(x + lean, y + 2 - size, "C" if color != "Y" else "D")


def crate(canvas, x, y):
    """Tomatoes and cabbages from the farm."""
    for dx, color in ((2, "tomato"), (9, "cabbage"), (17, "tomato"), (23, "tomato")):
        dark, light, top = ("r", "R", "P") if color == "tomato" else ("g", "G", "H")
        size = 7 if color == "tomato" else 9
        for yy in range(size):
            for xx in range(size):
                d = math.hypot(xx - size / 2 + 0.5, yy - size / 2 + 0.5)
                if d < size / 2 + 0.2:
                    canvas.dot(x + dx + xx, y - size + 3 + yy, "K" if d > size / 2 - 0.7 else top if xx + yy < size - 2 else light if xx + yy < size + 2 else dark)
        if color == "tomato":
            canvas.box(x + dx + 3, y - size + 3, 1, 2, "G")
    canvas.box(x, y, 32, 14, "K")
    for row in range(3):
        canvas.box(x + 1, y + 1 + row * 4, 30, 4, "M")
        canvas.box(x + 1, y + 1 + row * 4, 30, 1, "#cf8f56")
        canvas.box(x + 1, y + 4 + row * 4, 30, 1, "n")
    for post in (1, 27):
        canvas.box(x + post, y + 1, 4, 12, "#8d5530")
        canvas.box(x + post, y + 1, 1, 12, "#cf8f56")


def ease(value):
    value = max(0.0, min(1.0, value))
    return value * value * (3 - 2 * value)


def fox(canvas, x, sill_y, up, frame, blink=False, look=0, carrying=False):
    """A fox behind the edge of the sill. up is how many pixels of it can be seen."""
    if up <= 0:
        return
    y = sill_y - up
    canvas.sprite(FOX, x, y, bottom=sill_y)
    for ex, ey in FOX_EYES:
        if y + ey + 2 < sill_y:
            if blink:
                canvas.box(x + ex, y + ey, 2, 2, "O")
                canvas.box(x + ex, y + ey + 2, 2, 1, "K")
            else:
                canvas.dot(x + ex + (1 if look > 0 else 0), y + ey + 1, "W")
    if carrying:
        canvas.sprite(SLICE, x + 7, y + 14, bottom=sill_y + 1)


def puff(canvas, x, y, progress):
    """A cloud of steam that hides the pie for a moment while a fresh one takes its place."""
    if not 0 <= progress <= 1:
        return
    size = math.sin(math.pi * progress)
    for dx, dy, radius in ((-10, 2, 8), (10, 2, 8), (0, -2, 11), (-5, -7, 7), (6, -7, 7), (0, 4, 9), (17, 1, 9)):
        r = radius * size
        for yy in range(-12, 13):
            for xx in range(-12, 13):
                d = math.hypot(xx, yy)
                if d < r:
                    canvas.dot(x + dx + xx, y + dy + yy, "#ffffff" if d < r - 2.4 or yy < 0 else "#f3e2d2")


def sparkle(canvas, x, y, age, color="#fff6c8"):
    if 0 <= age < 5:
        size = (0, 1, 2, 1, 0)[age]
        for i in range(-size, size + 1):
            canvas.dot(x + i, y, color)
            canvas.dot(x, y + i, color)


# What happens in the loop, in frames.
PEEK, SNATCH, DUCK, GIFT, GONE, FRESH = 8, 27, 32, 38, 49, 51


def story(canvas, frame, sill_x, sill_y, width, pie_x, fox_x, draw_cloth):
    """A fox peeks over the edge, takes a slice, leaves berries, and then there is a fresh pie."""
    cut = SNATCH <= frame < FRESH + 3
    if frame < DUCK:
        up = 13 * ease((frame - PEEK) / 5) + 7 * ease((frame - SNATCH + 4) / 3)
        if PEEK + 7 <= frame < SNATCH - 4 and frame % 8 < 3:
            up -= 1
    else:
        up = 20 * (1 - ease((frame - DUCK) / 4))
    lunge = round(9 * (ease((frame - SNATCH + 4) / 3) - ease((frame - SNATCH) / 5)))
    canvas.sprite(PIE_CUT if cut else PIE, pie_x, sill_y - 11)
    fox(canvas, fox_x - lunge, sill_y + 1, round(up), frame, blink=frame in (17, 18), look=-1, carrying=frame >= SNATCH)
    if GIFT <= frame < FRESH + 3:
        drop = (3, 1, 0, 1, 0)[min(4, frame - GIFT)]
        canvas.sprite(BERRIES, pie_x + 29, sill_y - 7 - drop)
        sparkle(canvas, pie_x + 42, sill_y - 9, frame - GIFT - 2)
        sparkle(canvas, pie_x + 30, sill_y - 12, frame - GIFT - 4)
    draw_cloth()
    if PEEK + 4 <= frame < DUCK + 1 and up > 6:
        for paw in (-3, 20):
            canvas.sprite(PAW, fox_x - lunge + paw, sill_y - 2)
    strength = 1.0 if not cut else 0.8
    steam(canvas, pie_x + 14, sill_y - 12, frame, sill_y - 18 if sill_y < 40 else 30, strength)
    puff(canvas, pie_x + 18, sill_y - 6, (frame - GONE) / (FRAMES - 1 - GONE))


def banner_frame(frame):
    canvas = Canvas(240, 96)
    planks(canvas, 0, 0, 240, 96, 4)
    # Shade under the roof.
    for y in range(12):
        for x in range(240):
            if y < 6 or (x + y) % 2:
                canvas.dot(x, y, rgb("#3b1c16", 150 - y * 11))
    for x in range(240):
        canvas.dot(x, 0, "#5a2620")
        canvas.dot(x, 1, "#a8463a")
        canvas.dot(x, 2, "#c75f4a" if x % 12 else "#7d2f2b")
        canvas.dot(x, 3, "#a8463a" if x % 12 else "#7d2f2b")
        canvas.dot(x, 4, "#7d2f2b" if x % 12 not in (0, 1, 11) else "#5a2620")
    shutter(canvas, 122, 11, 15, 47)
    shutter(canvas, 221, 11, 15, 47)
    window(canvas, 141, 14, 76, 45, frame)
    # Light that falls on the wall below.
    sill_x, sill_y, width = 130, 60, 98
    canvas.box(sill_x, sill_y, width, 5, "#8d5530")
    canvas.box(sill_x, sill_y, width, 1, "#c98a55")
    canvas.box(sill_x, sill_y + 4, width, 1, "K")
    for x in range(sill_x, sill_x + width):
        canvas.dot(x, sill_y + 5, rgb("#1d0c10", 110))
        canvas.dot(x, sill_y + 6, rgb("#1d0c10", 60))
    story(canvas, frame, sill_x, sill_y, width, 146, 194, lambda: cloth(canvas, sill_x + 7, sill_y, width - 14, 8, frame))
    grass(canvas, 85, frame, 8)
    crate(canvas, 82, 73)
    title(canvas, "WINDOWSILL", 13, 24, ("#fffaf0", "#ffe6b8", "#f7c67e"), frame, 4)
    title(canvas, "DELIGHT", 25, 41, ("#ffd9a0", "#fba04b", "#e8762c"), frame, 9)
    label = "A FARMER'S DELIGHT ADD-ON"
    left = 13 + (text_width("WINDOWSILL", LETTERS, 2) - text_width(label, SMALL, 1)) // 2
    for px, py in text_pixels(label, SMALL, 1):
        canvas.dot(left + px, 60 + py + 1, "#4a2618")
    for px, py in text_pixels(label, SMALL, 1):
        canvas.dot(left + px, 60 + py, "#fff4e2")
    # Fluff in the evening light.
    rng = random.Random(3)
    for _ in range(11):
        x, y, speed, phase = rng.randrange(240), rng.randrange(18, 84), rng.choice((1, 2)), rng.random()
        t = (frame / FRAMES + phase) % 1
        xx = (x + 26 * speed * t) % 240
        canvas.dot(xx, y - 10 * t + 2 * math.sin(4 * math.pi * t), rgb("#fff0b8", round(230 * math.sin(math.pi * t))))
    return canvas.image


def logo_frame(frame):
    canvas = Canvas(64, 64)
    planks(canvas, 0, 0, 64, 64, 9)
    window(canvas, 7, 5, 50, 38, frame)
    canvas.box(1, 44, 62, 5, "#8d5530")
    canvas.box(1, 44, 62, 1, "#c98a55")
    canvas.box(1, 48, 62, 1, "K")
    canvas.box(1, 49, 62, 2, rgb("#1d0c10", 80))
    story(canvas, frame, 1, 44, 62, 6, 38, lambda: cloth(canvas, 4, 44, 56, 9, frame))
    # A frame with cut corners.
    for i in range(64):
        for x, y in ((i, 0), (i, 63), (0, i), (63, i)):
            canvas.dot(x, y, "K")
        for x, y in ((i, 1), (1, i)):
            if 1 <= i <= 62:
                canvas.dot(x, y, "#e0a268")
        for x, y in ((i, 62), (62, i)):
            if 1 <= i <= 62:
                canvas.dot(x, y, "#7a4a2a")
    for x, y in ((0, 0), (1, 0), (0, 1)):
        for cx, cy in ((x, y), (63 - x, y), (x, 63 - y), (63 - x, 63 - y)):
            canvas.image.putpixel((cx, cy), (0, 0, 0, 0))
    for cx, cy in ((1, 1), (62, 1), (1, 62), (62, 62)):
        canvas.dot(cx, cy, "K")
    return canvas.image


def tile(color):
    """The rounded background of an icon."""
    canvas = Canvas(32, 32)
    canvas.box(1, 0, 30, 32, "K")
    canvas.box(0, 1, 32, 30, "K")
    canvas.box(1, 1, 30, 30, color)
    canvas.box(1, 1, 30, 1, mix(color, "#ffffff", 0.5))
    canvas.box(1, 30, 30, 1, mix(color, "#3b1c16", 0.35))
    return canvas


def cooling_icon(frame):
    canvas = tile("#6fa8a0")
    canvas.sprite(PIE, 2, 18)
    steam(canvas, 15, 17, frame, 15)
    return canvas.image


def fox_icon(frame):
    canvas = tile("#8fbf6a")
    fox(canvas, 4, 30, 21 + (frame // 15) % 2, frame, blink=frame in (20, 21, 50, 51, 54, 55))
    canvas.box(1, 30, 30, 1, "#5b7d43")
    return canvas.image


def gift_icon(frame):
    canvas = tile("#f0c26a")
    hop = (0, 1, 2, 2, 1, 0)[frame % 30] if frame % 30 < 6 else 0
    canvas.box(9, 25, 14, 1, "#c4934a")
    canvas.sprite(BERRIES, 10, 16 - hop)
    for x, y, start in ((7, 11, 6), (24, 9, 16), (26, 21, 27), (15, 7, 38), (6, 21, 47)):
        sparkle(canvas, x, y, (frame - start) // 2, "#fffbe6")
    return canvas.image


def dog_icon(frame):
    canvas = tile("#7f93b8")
    fur = str.maketrans("OLDEW", "STtBW")
    y = 6 + (frame // 15) % 2
    canvas.sprite([row.translate(fur) for row in FOX], 4, y)
    for ex, ey in FOX_EYES:
        canvas.dot(4 + ex, y + ey + 1, "W")
    canvas.box(8, y + 18, 16, 4, "K")
    canvas.box(9, y + 18, 14, 3, "R")
    canvas.box(15, y + 20, 2, 2, "Y")
    return canvas.image


def divider(frame=0):
    """A strip of the cloth. A breath of wind runs along its hem once per loop, and frame 0 hangs still."""
    canvas = Canvas(240, 7)
    front = (frame - 1) * 42 / (FRAMES - 2)
    for x in range(240):
        behind = front - x // 8
        wind = 1 if 0 < behind < 12 and math.sin(2 * math.pi * behind / 4) > 0 else 0
        for y in range((3, 4, 5, 6, 6, 5, 4, 3)[x % 8] + wind):
            canvas.dot(x, y, gingham(x, y))
    return canvas.image


def save(name, frames, scale, disposal=1):
    big = [f.resize((f.width * scale, f.height * scale), Image.NEAREST) for f in frames]
    # One palette for all frames, with the last color for see-through pixels.
    sheet = Image.new("RGB", (frames[0].width, frames[0].height * len(frames)))
    for i, f in enumerate(frames):
        sheet.paste(f.convert("RGB"), (0, i * f.height))
    palette = sheet.quantize(255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    out = []
    for f in big:
        p = f.convert("RGB").quantize(palette=palette, dither=Image.Dither.NONE)
        p.paste(255, mask=f.getchannel("A").point(lambda a: 255 if a < 128 else 0))
        out.append(p)
    transparent = {"transparency": 255} if min(frames[0].getchannel("A").getextrema()) < 128 else {}
    out[0].save(OUT / name, save_all=True, append_images=out[1:], duration=FRAME_MS, loop=0, optimize=False, disposal=disposal, **transparent)


if __name__ == "__main__":
    save("banner.gif", [banner_frame(i) for i in range(FRAMES)], 4)
    logo = [logo_frame(i) for i in range(FRAMES)]
    save("logo.gif", logo, 8)
    for name, draw in (("cooling", cooling_icon), ("fox", fox_icon), ("gift", gift_icon), ("dog", dog_icon)):
        save(f"icon-{name}.gif", [draw(i) for i in range(FRAMES)], 3)
    # The hem uncovers what is behind it, so every frame has to start empty.
    save("divider.gif", [divider(i) for i in range(FRAMES)], 4, disposal=2)
    divider().resize((960, 28), Image.NEAREST).save(OUT / "divider.png", optimize=True)
    still = logo[22]
    still.resize((512, 512), Image.NEAREST).save(OUT / "logo.png", optimize=True)
    still.resize((128, 128), Image.NEAREST).save(ICON, optimize=True)
