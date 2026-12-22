#!/usr/bin/env python3
"""Builds Play Store graphics from raw emulator screenshots in store/raw (needs Pillow)."""
import os
from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), "..", "store")
RAW, SHOTS = os.path.join(ROOT, "raw"), os.path.join(ROOT, "screenshots")
os.makedirs(SHOTS, exist_ok=True)
APP_FONTS = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "font")
HEAD = ImageFont.truetype(os.path.join(APP_FONTS, "outfit_extrabold.ttf"), 92)  # the app's own display face
SUB = ImageFont.truetype(os.path.join(APP_FONTS, "inter_medium.ttf"), 42)

# Player colours and the home screen's blue
RED, BLUE, GREEN, YELLOW = (229, 72, 77), (62, 139, 255), (46, 184, 114), (255, 197, 61)
GROUND_TOP, GROUND_BOTTOM = (44, 62, 190), (18, 24, 92)

# --- screenshots: each app screen sits in a phone frame under a caption, on a 1080x1920 canvas (9:16, which Play
# accepts). Raw captures are 1080x2400; `top`/`height` crop off the status bar and keep clear of the banner ad,
# because store images must not show ads (the banner starts at y=2168).
SHOTS_SPEC = [  # (raw file, output name, crop top, crop height, glow colour, headline, subline)
    ("1_home", "1-home", 90, 2070, YELLOW, "Two classic games", "Ludo and Snakes & Ladders in one app"),
    ("2_ludo", "2-ludo", 70, 2075, RED, "Roll, race, capture", "Classic Ludo on a 3D board"),
    ("3_ludo6", "3-ludo-6", 70, 2075, GREEN, "Ludo for six", "A bigger board for the whole family"),
    ("4_snakes", "4-snakes", 70, 2075, BLUE, "Climb up, slide down", "First to 100 wins Snakes & Ladders"),
    ("5_setup", "5-setup", 80, 2075, YELLOW, "Play your way", "Friends or bots: Easy, Medium or Hard"),
    ("6_settings", "6-settings", 80, 2240, RED, "Your rules, your music", "House rules and 5 soundtracks"),
]
W, H = 1080, 1920
SS = 3  # draw masks and glows at 3x, then downsample, for smooth edges

def rounded_mask(size, radius):
    m = Image.new("L", (size[0] * SS, size[1] * SS), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, m.width - 1, m.height - 1), radius=radius * SS, fill=255)
    return m.resize(size, Image.LANCZOS)

def backdrop(glow):
    bg = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(bg)
    for y in range(H):
        t = y / H
        d.line((0, y, W, y), fill=tuple(int(a + (b - a) * t) for a, b in zip(GROUND_TOP, GROUND_BOTTOM)))
    halo = Image.new("RGB", (W, H), glow)  # a soft pool of the player colour behind the phone's top edge
    hm = Image.new("L", (W // 4, H // 4), 0)
    ImageDraw.Draw(hm).ellipse((W // 4 * .05, H // 4 * .12, W // 4 * .95, H // 4 * .55), fill=120)
    return Image.composite(halo, bg, hm.filter(ImageFilter.GaussianBlur(40)).resize((W, H), Image.LANCZOS))

def wrap(text, font, width, draw):
    words, lines = text.split(), [""]
    for w in words:
        trial = (lines[-1] + " " + w).strip()
        if draw.textlength(trial, font=font) <= width or not lines[-1]: lines[-1] = trial
        else: lines.append(w)
    return lines

for raw, out, top, height, glow, head, sub in SHOTS_SPEC:
    screen = Image.open(os.path.join(RAW, raw + ".png")).convert("RGB")
    screen = screen.crop((0, top, screen.width, top + height))
    canvas = backdrop(glow)
    d = ImageDraw.Draw(canvas)
    y = 110
    for line in wrap(head, HEAD, 960, d):
        d.text((W / 2, y), line, font=HEAD, fill="white", anchor="mt"); y += 104
    d.text((W / 2, y + 14), sub, font=SUB, fill=(214, 222, 245), anchor="mt")
    # phone: dark bezel with the screen inset, running off the bottom edge so the screen can stay large
    pw = 860
    bezel = 22
    sw = pw - 2 * bezel
    sh = round(screen.height * sw / screen.width)
    ph = sh + 2 * bezel
    px, py = (W - pw) // 2, y + 120
    shadow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(shadow).rounded_rectangle((px + 10, py + 30, px + pw - 10, py + ph), radius=96, fill=170)
    canvas.paste((4, 7, 18), (0, 0), shadow.filter(ImageFilter.GaussianBlur(36)))
    frame = Image.new("RGB", (pw, ph), (8, 11, 24))
    ImageDraw.Draw(frame).rounded_rectangle((2, 2, pw - 3, ph - 3), radius=94, outline=(58, 72, 120), width=3)  # rim light
    frame.paste(screen.resize((sw, sh), Image.LANCZOS), (bezel, bezel), rounded_mask((sw, sh), 74))
    canvas.paste(frame, (px, py), rounded_mask((pw, ph), 96))
    canvas.save(os.path.join(SHOTS, out + ".png"), optimize=True)
# drop shots from earlier layouts so the folder holds exactly what to upload
for f in os.listdir(SHOTS):
    if f.endswith(".png") and f[:-4] not in {s[1] for s in SHOTS_SPEC}: os.remove(os.path.join(SHOTS, f))

# icon-512.png is the launcher artwork (ic_launcher_bg + ic_launcher_fg), not made here

# --- 1024x500 feature graphic: logo on the left, the real game board and the dice on the right; built at 2x
import math
RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable-nodpi")
W, H, K = 1024, 500, 2

def art(name): return Image.open(os.path.join(RES, name + ".webp")).convert("RGBA")
def fit(im, w): return im.resize((w * K, round(im.height * w * K / im.width)), Image.LANCZOS)
def font(name, size): return ImageFont.truetype(os.path.join(APP_FONTS, name + ".ttf"), size * K)

def cut_board():
    """The board from a screenshot without the brown table: everything brown that is connected to the edge goes."""
    im = Image.open(os.path.join(RAW, "board.png")).convert("RGB").crop((0, 816, 1080, 1527))
    r, g, b = im.split()
    table = Image.new("L", im.size); table.putdata([255 if x > y >= z and x - z > 14 and x < 150 and y < 90 else 0 for x, y, z in zip(r.getdata(), g.getdata(), b.getdata())])
    big = Image.new("L", (im.width + 2, im.height + 2), 255); big.paste(table, (1, 1))
    ImageDraw.floodfill(big, (0, 0), 128)
    mask = big.crop((1, 1, im.width + 1, im.height + 1)).point(lambda v: 0 if v == 128 else 255)
    im.putalpha(mask.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(.8)))
    return im.crop(im.getchannel("A").getbbox())

def drop(canvas, im, x, y, blur=14, dy=12, alpha=150):
    sh = Image.new("RGBA", canvas.size); sh.paste((6, 8, 50, alpha), (x, y + dy * K), im.getchannel("A").point(lambda v: v * alpha // 255))
    canvas.alpha_composite(sh.filter(ImageFilter.GaussianBlur(blur * K))); canvas.alpha_composite(im, (x, y))

fg = Image.new("RGBA", (W * K, H * K))
glow = Image.radial_gradient("L").resize((1500 * K, 1100 * K))  # 0 in the middle, 255 at the rim
glow = glow.crop((750 * K - 690 * K, 550 * K - 230 * K, 750 * K + 334 * K, 550 * K + 270 * K))
fg.paste(Image.composite(Image.new("RGB", fg.size, (17, 22, 104)), Image.new("RGB", fg.size, (72, 112, 255)), glow.point(lambda v: min(255, int(v * 1.35)))))
rays = Image.new("RGBA", fg.size); d = ImageDraw.Draw(rays); cx, cy = 690 * K, 230 * K
for a in range(0, 360, 20):  # sunburst behind the board
    p = [(cx + 1400 * K * math.cos(math.radians(a + o)), cy + 1400 * K * math.sin(math.radians(a + o))) for o in (0, 10)]
    d.polygon([(cx, cy), *p], fill=(255, 255, 255, 20))
fg.alpha_composite(rays)

board = fit(cut_board(), 590)
drop(fg, board, 418 * K, 72 * K, blur=16, dy=20, alpha=190)

logo = art("art_logo_home"); logo = fit(logo.crop((0, 0, logo.width, int(logo.height * .885))), 440)
soft = Image.new("L", logo.size); m = 34 * K  # the logo picture has its own dark glow: fade it out before it reaches the picture's edge
ImageDraw.Draw(soft).rounded_rectangle((m, -m, logo.width - m, logo.height - m * .45), 90 * K, fill=255)
soft = soft.filter(ImageFilter.GaussianBlur(13 * K))
logo.putalpha(ImageChops.multiply(logo.getchannel("A"), soft))
fg.alpha_composite(logo, (4 * K, 26 * K))

d = ImageDraw.Draw(fg)
f = font("outfit_extrabold", 28); t = "+ Snakes & Ladders"; w = d.textlength(t, font=f) / K + 44; x = 222 - w / 2; y = 352
d.rounded_rectangle((x * K, (y + 5) * K, (x + w) * K, (y + 57) * K), 26 * K, fill=(184, 112, 0))
d.rounded_rectangle((x * K, y * K, (x + w) * K, (y + 52) * K), 26 * K, fill=(255, 200, 36), outline=(255, 239, 160), width=3 * K)
d.text(((x + w / 2) * K, (y + 26) * K), t, font=f, fill=(92, 46, 0), anchor="mm")
d.text((222 * K, 436 * K), "2–6 players  •  Play offline", font=font("outfit_semibold", 23), fill="white", anchor="mm")

dice = art("ic_launcher_fg"); dice = fit(dice.crop(dice.getchannel("A").getbbox()), 226)
fg.alpha_composite(dice, (610 * K, 285 * K))
for sx, sy, r in ((452, 60, 11), (985, 52, 13), (560, 34, 7), (884, 26, 8), (30, 330, 8)):  # sparkles
    pts = [((sx + (r if i % 2 == 0 else r * .22) * math.cos(i * math.pi / 4)) * K, (sy + (r if i % 2 == 0 else r * .22) * math.sin(i * math.pi / 4)) * K) for i in range(8)]
    d.polygon(pts, fill=(255, 240, 180))
fg.convert("RGB").resize((W, H), Image.LANCZOS).save(os.path.join(ROOT, "feature-graphic.png"), optimize=True)
print("ok")
