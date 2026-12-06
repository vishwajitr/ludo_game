#!/usr/bin/env python3
"""Builds Play Store graphics from raw emulator screenshots in store/raw (needs Pillow)."""
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), "..", "store")
RAW, SHOTS = os.path.join(ROOT, "raw"), os.path.join(ROOT, "screenshots")
os.makedirs(SHOTS, exist_ok=True)
FONT = "/System/Library/Fonts/Helvetica.ttc"
APP_FONTS = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "font")
HEAD = ImageFont.truetype(os.path.join(APP_FONTS, "outfit_extrabold.ttf"), 92)  # the app's own display face
SUB = ImageFont.truetype(os.path.join(APP_FONTS, "inter_medium.ttf"), 42)

# Player colours and the Midnight Royal ground, as in ui/Theme.kt
RED, BLUE, GREEN, YELLOW = (229, 72, 77), (62, 139, 255), (46, 184, 114), (255, 197, 61)
GROUND_TOP, GROUND_BOTTOM = (28, 42, 92), (14, 22, 48)

# --- screenshots: each app screen sits in a phone frame under a caption, on a 1080x1920 canvas (9:16, which Play
# accepts). Raw captures are 1080x2400; `top`/`height` crop off the status bar and keep clear of the banner ad,
# because store images must not show ads (the banner starts at y=2168).
SHOTS_SPEC = [  # (raw file, output name, crop top, crop height, glow colour, headline, subline)
    ("1_home", "1-home", 100, 2040, YELLOW, "Two classic games", "Ludo and Snakes & Ladders in one app"),
    ("3_game", "2-ludo", 100, 1920, RED, "Roll, race, capture", "Classic Ludo rules, plus house rules"),
    ("6_snakes_game", "3-snakes", 100, 2050, GREEN, "Climb up, slide down", "First to 100 wins Snakes & Ladders"),
    ("4_game", "4-bots", 100, 1920, BLUE, "Bots that think ahead", "Easy, Medium or Hard computer players"),
    ("2_setup", "5-setup", 100, 2040, YELLOW, "Play your way", "2 to 4 players, friends or computer"),
    ("5_snakes_setup", "6-snakes-setup", 100, 2050, RED, "Its own leaderboard", "Track Snakes & Ladders wins apart from Ludo"),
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

# --- 512x512 icon (same artwork as the adaptive launcher icon), drawn at 4x and downsampled
S = 2048
icon = Image.new("RGB", (S, S), "#2B1F5C")
d = ImageDraw.Draw(icon)
d.rounded_rectangle((S * .17, S * .21, S * .83, S * .79), radius=S * .09, fill="white")
for (cx, cy, col) in ((.36, .39, "#ED1C24"), (.64, .39, "#00A14B"), (.36, .61, "#29B0FF"), (.64, .61, "#FFDD1A")):
    d.ellipse((S * (cx - .11), S * (cy - .11), S * (cx + .11), S * (cy + .11)), fill=col)
icon.resize((512, 512), Image.LANCZOS).save(os.path.join(ROOT, "icon-512.png"), optimize=True)

# --- 1024x500 feature graphic: navy backdrop, title on the left, the board on the right
W, H = 1024, 500
fg = Image.new("RGB", (W, H), "#0B1F44")
g = ImageDraw.Draw(fg)
for y in range(H):  # subtle vertical gradient
    t = y / H
    g.line((0, y, W, y), fill=(int(11 + 10 * t), int(31 + 20 * t), int(68 + 30 * t)))
board = Image.open(os.path.join(RAW, "3_game.png")).convert("RGB").crop((42, 486, 1038, 1482)).resize((400, 400), Image.LANCZOS)
mask = Image.new("L", board.size, 0)
ImageDraw.Draw(mask).rounded_rectangle((0, 0, 400, 400), radius=24, fill=255)
shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
ImageDraw.Draw(shadow).rounded_rectangle((570, 70, 970, 470), radius=24, fill=(0, 0, 0, 150))
fg.paste(shadow, (0, 0), shadow.filter(ImageFilter.GaussianBlur(14)))
fg.paste(board, (580, 50), mask)
g = ImageDraw.Draw(fg)
g.text((60, 130), "Ludo", font=ImageFont.truetype(FONT, 150, index=1), fill="white")
g.text((64, 310), "+ Snakes & Ladders", font=ImageFont.truetype(FONT, 38), fill="#BFD6FF")
g.text((64, 360), "2-4 players  |  Smart bots  |  Offline", font=ImageFont.truetype(FONT, 30), fill="#8FB0E8")
fg.save(os.path.join(ROOT, "feature-graphic.png"), optimize=True)
print("ok")
