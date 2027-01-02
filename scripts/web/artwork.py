#!/usr/bin/env python3
"""Draws WFHub's own section, category and activity artwork: `python3 scripts/web/artwork.py` (needs Pillow and numpy).

Nothing here comes from the game. Every picture stands for a category, never for one season, event, challenge or item, so new
game content needs no new picture. The look: dark void, gold ornament, one accent colour per subject.
"""
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

PUBLIC = Path(__file__).resolve().parents[2] / "apps/wfhub-web/public"
SS = 3  # drawn larger, then scaled down

GOLD = (233, 196, 120)
IVORY = (238, 234, 222)
DISC = (255, 229, 151)
INK = (20, 18, 16)
CYAN = (80, 214, 232)
RED = (236, 82, 72)
VIOLET = (168, 128, 255)
GREEN = (126, 214, 120)
AMBER = (246, 160, 64)
BLUE = (96, 150, 255)


# ---- shapes: everything is drawn into a mask on a 100 x 100 field (banners use their own width) ----

class Mask:
    def __init__(self, w=100, h=100, px=512):
        self.k = px * SS / h
        self.image = Image.new("L", (round(w * self.k), round(h * self.k)), 0)
        self.d = ImageDraw.Draw(self.image)

    def _p(self, pts):
        return [(x * self.k, y * self.k) for x, y in pts]

    def poly(self, pts, v=255):
        self.d.polygon(self._p(pts), fill=v)

    def line(self, pts, width, v=255):
        p, w = self._p(pts), width * self.k
        self.d.line(p, fill=v, width=round(w), joint="curve")
        for x, y in (p[0], p[-1]):
            self.d.ellipse((x - w / 2, y - w / 2, x + w / 2, y + w / 2), fill=v)

    def loop(self, pts, width, v=255):
        self.line(list(pts) + [pts[0], pts[1]], width, v)

    def circle(self, x, y, r, v=255, width=None):
        box = [(x - r) * self.k, (y - r) * self.k, (x + r) * self.k, (y + r) * self.k]
        if width:
            self.d.ellipse(box, outline=v, width=round(width * self.k))
        else:
            self.d.ellipse(box, fill=v)

    def arc(self, x, y, r, a0, a1, width, v=255):
        self.line([polar(x, y, r, a0 + (a1 - a0) * i / 48) for i in range(49)], width, v)


def polar(x, y, r, deg):
    return x + r * math.cos(math.radians(deg)), y + r * math.sin(math.radians(deg))


def ngon(x, y, r, n, start=-90):
    return [polar(x, y, r, start + 360 * i / n) for i in range(n)]


def star(x, y, r, inner, n, start=-90):
    return [polar(x, y, r if i % 2 == 0 else inner, start + 180 * i / n) for i in range(2 * n)]


def diamond(x, y, w, h):
    return [(x, y - h), (x + w, y), (x, y + h), (x - w, y)]


def bez(a, b, c, d, n=24):
    return [tuple((1 - t) ** 3 * a[i] + 3 * (1 - t) ** 2 * t * b[i] + 3 * (1 - t) * t * t * c[i] + t ** 3 * d[i] for i in (0, 1))
            for t in (j / n for j in range(n + 1))]


def mirror(pts):
    return [(100 - x, y) for x, y in pts]


# ---- symbols: one per category. `m` draws, v=0 cuts ----

def s_alerts(m):
    m.loop([(50, 12), (90, 82), (10, 82)], 7)
    m.line([(50, 36), (50, 58)], 9)
    m.poly(diamond(50, 72, 6, 6))


def s_arbitration(m):
    m.line([(50, 16), (50, 82)], 6); m.line([(30, 84), (70, 84)], 7); m.line([(18, 30), (82, 30)], 6)
    m.poly(diamond(50, 15, 8, 10))
    for x in (22, 78):
        m.line([(x - 13, 58), (x, 30), (x + 13, 58)], 3.5)
        m.poly([(x - 15, 58), (x + 15, 58), (x + 8, 68), (x - 8, 68)])


def s_archon(m):
    m.poly([(50, 10), (68, 40), (50, 90), (32, 40)])
    m.line([(50, 22), (50, 74)], 4, 0); m.line([(38, 42), (62, 42)], 4, 0)
    for side in (lambda p: p, mirror):
        m.poly(side([(8, 16), (28, 34), (34, 62), (20, 46)]))


def s_trader(m):  # a sealed chest of the travelling trader
    m.poly([(16, 44), (26, 26), (74, 26), (84, 44)])
    m.poly([(16, 50), (84, 50), (78, 80), (22, 80)])
    m.line([(32, 28), (32, 78)], 4, 0); m.line([(68, 28), (68, 78)], 4, 0)
    m.poly(diamond(50, 48, 11, 14), 0); m.poly(diamond(50, 48, 6, 8))
    m.poly(diamond(50, 13, 6, 8))


def s_deals(m):  # a price tag
    m.poly([(16, 20), (52, 20), (86, 54), (54, 86), (20, 52)])
    m.circle(31, 34, 6, 0)
    m.line([(43, 66), (65, 44)], 5, 0); m.circle(45, 47, 5, 0); m.circle(63, 63, 5, 0)


def s_construction(m):  # a shipyard gantry over a hull
    m.line([(16, 84), (34, 16), (66, 16), (84, 84)], 6)
    m.line([(8, 85), (92, 85)], 6); m.line([(50, 18), (50, 40)], 3.5)
    m.poly([(26, 52), (50, 40), (74, 52), (64, 70), (36, 70)])
    m.line([(34, 55), (66, 55)], 3, 0)


def s_cycles(m):  # day and night
    m.circle(50, 50, 20)
    m.circle(59, 43, 17, 0)
    for a in (-100, 80):
        m.arc(50, 50, 36, a, a + 130, 6)
        tip, left, right = polar(50, 50, 36, a + 160), polar(50, 50, 47, a + 134), polar(50, 50, 25, a + 134)
        m.poly([tip, left, right])


def s_events(m):
    m.poly(star(50, 50, 44, 10, 4))
    m.poly(star(50, 50, 27, 8, 4, -45))
    m.poly(diamond(50, 50, 8, 8), 0)


def s_fissures(m):  # a tear in the void
    m.poly([(55, 6), (42, 34), (52, 46), (38, 66), (46, 94), (58, 70), (49, 57), (64, 36), (54, 26)])
    for side in (lambda p: p, mirror):
        m.line(side(bez((30, 18), (10, 34), (10, 66), (30, 82))), 5.5)
    m.poly(diamond(25, 50, 5, 8)); m.poly(diamond(77, 50, 5, 8))


def s_invasions(m):  # two blades crossing
    for side in (lambda p: p, mirror):
        m.poly(side([(16, 12), (30, 16), (68, 62), (60, 70)]))
        m.line(side([(52, 76), (76, 54)]), 6)
        m.line(side([(68, 70), (80, 84)]), 7)


def s_market(m):  # two coins trading
    m.loop(ngon(38, 40, 25, 6), 6); m.poly(diamond(38, 40, 8, 11))
    m.poly(ngon(66, 64, 27, 6), 0); m.poly(ngon(66, 64, 22, 6)); m.poly(diamond(66, 64, 8, 11), 0)


def s_news(m):
    m.poly([(16, 40), (34, 40), (68, 18), (68, 74), (34, 58), (16, 58)])
    m.poly([(26, 58), (38, 58), (44, 82), (32, 82)])
    m.arc(68, 46, 14, -50, 50, 5); m.arc(68, 46, 25, -42, 42, 5)


def s_nightwave(m):  # a pirate broadcast from a lattice mast
    m.poly(diamond(50, 32, 11, 14))
    m.line([(50, 46), (34, 90)], 4); m.line([(50, 46), (66, 90)], 4)
    m.line([(44, 62), (60, 74), (38, 80)], 2.5); m.line([(56, 62), (40, 74), (62, 80)], 2.5)
    for r in (22, 36):
        m.arc(50, 32, r, -42, 42, 5.5); m.arc(50, 32, r, 138, 222, 5.5)


def s_outpost(m):  # an eye watching from orbit
    upper = bez((8, 50), (28, 18), (72, 18), (92, 50))
    m.loop(upper + [(x, 100 - y) for x, y in reversed(upper)], 6)
    m.poly(star(50, 50, 22, 9, 4)); m.circle(50, 50, 4, 0)
    m.poly(diamond(50, 11, 5, 7)); m.poly(diamond(50, 89, 5, 7))


def s_simaris(m):  # a scanner lattice
    m.loop(ngon(50, 50, 40, 6), 6)
    m.poly(ngon(50, 50, 20, 6))
    m.circle(50, 50, 9, 0); m.circle(50, 50, 4)
    for x, y in ngon(50, 50, 30, 6):
        m.circle(x, y, 3.5)


def s_sortie(m):  # three missions, one above the other
    for i, y in enumerate((24, 47, 70)):
        m.line([(22 + i * 2, y + 14), (50, y - 6), (78 - i * 2, y + 14)], 8.5)


def s_steelpath(m):  # a blade in a broken ring
    m.poly([(50, 6), (59, 22), (55, 66), (45, 66), (41, 22)])
    m.line([(30, 68), (70, 68)], 7); m.line([(50, 70), (50, 88)], 7); m.poly(diamond(50, 91, 6, 6))
    for a in (145, -35):
        m.arc(50, 48, 36, a - 5, a + 75, 5.5)
    m.line([(50, 18), (50, 58)], 2.5, 0)


def s_warframes(m):  # an original helm, swept crest
    m.poly([(50, 24), (66, 34), (68, 56), (58, 78), (50, 90), (42, 78), (32, 56), (34, 34)])
    m.poly([(50, 4), (57, 30), (50, 46), (43, 30)])
    for side in (lambda p: p, mirror):
        m.poly(side([(30, 44), (8, 12), (22, 58), (38, 70)]))
        m.poly(side([(37, 47), (47, 54), (46, 59), (36, 54)]), 0)
    m.line([(50, 50), (50, 88)], 2.5, 0)


def s_primary(m):  # a long gun
    m.poly([(6, 42), (24, 38), (70, 38), (72, 42), (94, 42), (94, 48), (72, 48), (68, 54), (44, 54), (40, 72), (30, 70), (32, 54), (20, 54), (8, 64)])
    m.line([(30, 31), (56, 31)], 6); m.line([(36, 34), (36, 38)], 4); m.line([(50, 34), (50, 38)], 4)
    m.line([(26, 46), (64, 46)], 2.5, 0); m.poly([(48, 54), (58, 54), (56, 66), (48, 66)])


def s_secondary(m):  # a sidearm
    m.poly([(12, 30), (80, 30), (88, 36), (88, 48), (52, 48), (48, 54), (44, 82), (24, 82), (32, 50), (12, 46)])
    m.line([(50, 58), (60, 58), (64, 50)], 3.5)
    m.line([(22, 38), (74, 38)], 3, 0); m.poly([(82, 22), (86, 30), (74, 30)])


def s_melee(m):
    m.poly([(86, 8), (82, 34), (42, 72), (30, 60), (66, 22)])
    m.line([(20, 52), (50, 82)], 7); m.line([(34, 68), (18, 84)], 8); m.poly(diamond(13, 89, 7, 7))
    m.line([(40, 62), (76, 20)], 2.5, 0)


def s_archwing(m):
    m.poly([(50, 22), (58, 38), (54, 70), (50, 86), (46, 70), (42, 38)])
    for side in (lambda p: p, mirror):
        m.poly(side([(40, 40), (6, 14), (16, 40), (38, 52)]))
        m.poly(side([(40, 56), (10, 44), (22, 62), (42, 66)]))
        m.poly(side([(42, 70), (24, 70), (34, 82), (46, 76)]))


def s_archgun(m):  # a heavy cannon
    m.poly([(8, 34), (44, 30), (56, 38), (92, 38), (92, 46), (60, 46), (60, 54), (92, 54), (92, 62), (56, 62), (46, 70), (24, 68), (8, 60)])
    m.circle(30, 50, 11, 0); m.circle(30, 50, 5)
    m.poly([(30, 68), (42, 68), (38, 86), (28, 86)])


def s_archmelee(m):  # a great scythe-blade
    m.line([(18, 88), (68, 30)], 7)
    m.poly(bez((62, 36), (30, 8), (64, 2), (94, 20)) + bez((94, 20), (70, 20), (64, 30), (74, 44))[1:])
    m.poly(diamond(36, 67, 7, 7)); m.poly(diamond(16, 90, 6, 6))


def s_sentinels(m):  # a hovering drone
    m.poly([(50, 20), (70, 36), (64, 62), (50, 70), (36, 62), (30, 36)])
    m.circle(50, 44, 10, 0); m.circle(50, 44, 5)
    for side in (lambda p: p, mirror):
        m.poly(side([(24, 34), (6, 46), (12, 74), (22, 56)]))
    m.poly([(44, 74), (56, 74), (50, 92)])


def s_sentinelweapons(m):  # a drone's barrel ring
    m.circle(40, 50, 25, width=8); m.circle(40, 50, 8)
    for a in (0, 90, 180, 270):
        m.line([polar(40, 50, 14, a), polar(40, 50, 22, a)], 4)
    m.poly([(62, 40), (92, 44), (92, 48), (66, 48)]); m.poly([(62, 60), (92, 56), (92, 52), (66, 52)])


def s_pets(m):  # a paw
    m.poly(bez((50, 46), (68, 46), (86, 80), (66, 84)) + bez((66, 84), (56, 78), (44, 78), (34, 84))[1:] + bez((34, 84), (14, 80), (32, 46), (50, 46))[1:])
    for x, y, r in ((20, 46, 9), (38, 24, 10), (62, 24, 10), (80, 46, 9)):
        m.circle(x, y, r)


def s_mods(m):  # a mod card with its rank pips
    m.loop([(28, 10), (72, 10), (80, 18), (80, 82), (72, 90), (28, 90), (20, 82), (20, 18)], 5.5)
    m.poly(diamond(50, 40, 15, 19)); m.poly(diamond(50, 40, 6, 8), 0)
    m.line([(34, 68), (66, 68)], 4)
    for x in (34, 44.5, 55.5, 66):
        m.poly(diamond(x, 79, 3.5, 3.5))


def s_arcanes(m):
    m.circle(50, 50, 40, width=5)
    m.loop(ngon(50, 50, 32, 3), 4); m.loop(ngon(50, 50, 32, 3, 90), 4)
    m.circle(50, 50, 13, 0); m.poly(diamond(50, 50, 8, 11))


def s_relics(m):  # a sealed relic
    m.poly([(50, 6), (76, 28), (72, 72), (50, 94), (28, 72), (24, 28)])
    m.loop([(50, 18), (65, 33), (62, 68), (50, 81), (38, 68), (35, 33)], 3, 0)
    m.line([(50, 20), (45, 40), (55, 54), (47, 80)], 4, 0)


def s_resources(m):  # a cluster of ore
    for pts in ([(48, 10), (64, 34), (58, 78), (40, 78), (34, 34)], [(18, 40), (32, 48), (38, 82), (18, 84), (8, 62)],
                [(74, 34), (90, 56), (82, 82), (62, 82), (64, 52)]):
        m.poly(pts)
    m.line([(48, 14), (50, 74)], 2.5, 0); m.line([(12, 88), (88, 88)], 5)


def s_fish(m):
    upper = bez((12, 50), (32, 20), (60, 22), (74, 50))
    m.poly(upper + [(x, 100 - y) for x, y in reversed(upper)])
    m.poly([(70, 50), (92, 28), (86, 50), (92, 72)])
    m.circle(28, 45, 4.5, 0); m.line(bez((42, 34), (50, 44), (50, 56), (42, 66)), 3, 0)
    m.poly([(40, 30), (58, 14), (58, 32)])


def s_quests(m):  # an open chronicle
    for side in (lambda p: p, mirror):
        m.poly(side([(8, 30), (28, 24), (47, 34), (47, 82), (28, 72), (8, 78)]))
        for y in (40, 50, 60):
            m.line(side([(16, y), (39, y + 5)]), 2.5, 0)
    m.poly(star(50, 14, 12, 3.5, 4))


def s_node(m):  # a world and its orbit
    m.circle(50, 50, 24)
    ring = [(50 + 44 * math.cos(t), 50 + 13 * math.sin(t)) for t in (i / 60 * math.tau for i in range(61))]
    ring = [(50 + (x - 50) * 0.92 - (y - 50) * -0.38, 50 + (x - 50) * -0.38 + (y - 50) * 0.92) for x, y in ring]
    m.line(ring[:32], 9, 0); m.line(ring, 4.5)
    m.circle(*ring[50], 6)


def s_enemy(m):  # a hostile in the sights
    m.circle(50, 50, 38, width=5)
    for a in (0, 90, 180, 270):
        m.line([polar(50, 50, 30, a), polar(50, 50, 47, a)], 5)
    m.poly([(34, 38), (46, 46), (46, 54), (36, 48)]); m.poly(mirror([(34, 38), (46, 46), (46, 54), (36, 48)]))
    m.poly([(40, 62), (60, 62), (55, 72), (45, 72)])


def s_railjack(m):
    m.poly([(50, 6), (60, 34), (58, 74), (50, 66), (42, 74), (40, 34)])
    for side in (lambda p: p, mirror):
        m.poly(side([(38, 42), (12, 76), (16, 86), (38, 70)]))
        m.line(side([(24, 58), (24, 40)]), 3.5)
    m.line([(44, 80), (44, 90)], 5); m.line([(56, 80), (56, 90)], 5); m.line([(50, 18), (50, 50)], 2.5, 0)


def s_gear(m):
    for i in range(8):
        m.line([polar(50, 50, 24, i * 45), polar(50, 50, 39, i * 45)], 11)
    m.circle(50, 50, 30); m.circle(50, 50, 15, 0); m.poly(diamond(50, 50, 7, 9))


def s_skins(m):  # two swatches of colour and a cloth
    m.loop(diamond(50, 30, 16, 22), 5); m.poly(diamond(30, 66, 16, 22)); m.poly(diamond(70, 66, 16, 22))
    m.poly(diamond(70, 66, 7, 10), 0); m.poly(diamond(50, 30, 6, 9))


def s_sigils(m):
    m.loop(diamond(50, 50, 38, 44), 5)
    m.loop(ngon(50, 50, 18, 6), 4); m.circle(50, 50, 6)
    for x, y in ((50, 6), (88, 50), (50, 94), (12, 50)):
        m.circle(x, y, 5)
    for x, y in ngon(50, 50, 18, 6):
        m.circle(x, y, 3.5)


def s_glyphs(m):  # a framed portrait mark
    m.loop(ngon(50, 50, 42, 8, -67.5), 5.5)
    m.circle(50, 40, 12)
    m.poly(bez((26, 76), (32, 50), (68, 50), (74, 76)) + [(60, 84), (40, 84)])


def s_ability(m):  # a burst of power from a hand-held core
    m.poly(star(50, 50, 44, 14, 8))
    m.circle(50, 50, 20, 0); m.circle(50, 50, 13)


def s_item(m):  # a crate: anything traded that has no category
    m.loop(ngon(50, 50, 40, 6), 6)
    for a in (30, 150, 270):
        m.line([(50, 50), polar(50, 50, 38, a)], 5)
    m.poly(diamond(50, 27, 12, 8))


def s_daily(m):  # Nightwave daily: one mark
    s_frame(m, 1)


def s_weekly(m):
    s_frame(m, 2)


def s_elite(m):
    s_frame(m, 3)


def s_frame(m, rank):
    m.loop(diamond(50, 52, 34, 44), 4); m.loop(diamond(50, 52, 26, 34), 1.8)
    for i in range(rank):
        x = 50 + (i - (rank - 1) / 2) * 12
        y = 44 if rank == 3 and i == 1 else 52
        m.poly(diamond(x, y, 5, 10))
    if rank > 1:
        for side in (lambda p: p, mirror):
            m.poly(side([(16, 40), (3, 30), (12, 52), (3, 74), (16, 64)]))
    if rank > 2:
        m.poly(star(50, 5, 9, 3, 4))
        for side in (lambda p: p, mirror):
            m.poly(side([(28, 24), (18, 6), (36, 18)]))


# ---- rendering ----

def gradient(size, top, bottom):
    t = np.linspace(0, 1, size[1])[:, None, None]
    column = np.array(top) * (1 - t) + np.array(bottom) * t
    return Image.fromarray(np.broadcast_to(column, (size[1], size[0], 3)).astype(np.uint8)).convert("RGBA")


def paint(mask, fill):
    layer = fill.copy() if isinstance(fill, Image.Image) else Image.new("RGBA", mask.size, fill + (255,))
    layer.putalpha(ImageChops.multiply(layer.getchannel("A"), mask))
    return layer


def glow(canvas, mask, color, radius, strength=1.0):
    soft = mask.filter(ImageFilter.GaussianBlur(radius)).point(lambda v: min(255, int(v * strength)))
    canvas.alpha_composite(paint(soft, color))


def mix(a, b, t):
    return tuple(round(x * (1 - t) + y * t) for x, y in zip(a, b))


def category(symbol, accent, px=384):
    """A category picture on a transparent ground: accent halo, fine orbit ring, ivory-to-gold symbol."""
    ring = Mask(px=px)
    ring.circle(50, 50, 47, width=0.5)
    for a in (-90, 30, 150):
        ring.arc(50, 50, 47, a - 16, a + 16, 1.6)
        ring.poly(diamond(*polar(50, 50, 47, a + 60), 1.6, 1.6))
    inner = Mask(px=px)
    symbol(inner)
    size = inner.image.size
    mask = Image.new("L", size, 0)
    small = inner.image.resize((round(size[0] * 0.68), round(size[1] * 0.68)), Image.LANCZOS)
    mask.paste(small, ((size[0] - small.width) // 2, (size[1] - small.height) // 2))

    canvas = Image.new("RGBA", size, (0, 0, 0, 0))
    halo = Image.new("L", size, 0)
    ImageDraw.Draw(halo).ellipse((size[0] * 0.24, size[1] * 0.24, size[0] * 0.76, size[1] * 0.76), fill=90)
    glow(canvas, halo, accent, size[0] * 0.11)
    canvas.alpha_composite(paint(ring.image.point(lambda v: v * 150 // 255), accent))
    glow(canvas, mask, accent, size[0] * 0.035, 1.3)
    # a dark offset copy gives depth, an accent edge under the metal gives the Orokin-like inlay
    off = round(size[0] * 0.012)
    canvas.alpha_composite(paint(ImageChops.offset(mask, off, off * 2), mix(accent, (0, 0, 0), 0.55)))
    canvas.alpha_composite(paint(mask, gradient(size, (255, 250, 236), GOLD)))
    return canvas.resize((px, px), Image.LANCZOS)


def activity(symbol, px=192):
    """The Activities list icon: dark symbol on a gold disc (the apps hue-shift the disc with the chosen theme)."""
    m = Mask(px=px)
    symbol(m)
    size = m.image.size
    canvas = Image.new("RGBA", size, (0, 0, 0, 0))
    disc = Image.new("L", size, 0)
    ImageDraw.Draw(disc).ellipse((0, 0, size[0] - 1, size[1] - 1), fill=255)
    canvas.alpha_composite(paint(disc, DISC))
    small = m.image.resize((round(size[0] * 0.66), round(size[1] * 0.66)), Image.LANCZOS)
    mask = Image.new("L", size, 0)
    mask.paste(small, ((size[0] - small.width) // 2, (size[1] - small.height) // 2))
    canvas.alpha_composite(paint(mask, INK))
    return canvas.resize((px, px), Image.LANCZOS)


def emblem(symbol, px=192):
    """A flat white mark (Nightwave challenge kinds)."""
    m = Mask(px=px)
    symbol(m)
    return paint(m.image, (255, 255, 255)).resize((px, px), Image.LANCZOS)


def banner(symbol, width, accent, second, seed, at, scale, height=580):
    """A section header: void sky, drifting shards, orbit rings and the section's symbol on the right.
    `at` places the symbol (fractions of the picture) and `scale` sizes it: the cards crop the sides and write on the left, and
    on the Nightwave card also on the lower right."""
    W = width / height * 100
    rng = np.random.default_rng(seed)
    base = Mask(W, px=height)
    size = base.image.size
    canvas = gradient(size, mix((10, 11, 18), accent, 0.10), (6, 6, 10))
    cx, cy = W * at[0], 100 * at[1]

    def blob(x, y, r, color, alpha):
        m = Mask(W, px=height)
        m.circle(x, y, r, alpha)
        glow(canvas, m.image, color, r * 0.55 * m.k)

    blob(cx, cy, 52, accent, 150)
    blob(W * 0.34, -6, 44, second, 90)
    blob(W + 2, 104, 40, second, 110)

    stars = Mask(W, px=height)
    for _ in range(int(W)):
        stars.circle(rng.uniform(0, W), rng.uniform(0, 100), rng.uniform(0.12, 0.42), int(rng.uniform(50, 190)))
    canvas.alpha_composite(paint(stars.image, IVORY))

    rays = Mask(W, px=height)
    for a in range(0, 360, 6):
        rays.line([polar(cx, cy, 52, a), polar(cx, cy, 52 + rng.uniform(8, 70), a)], 0.22, int(rng.uniform(30, 90)))
    canvas.alpha_composite(paint(rays.image, accent))

    rings = Mask(W, px=height)
    for r, w in ((34, 0.5), (41, 0.25), (52, 0.35)):
        rings.circle(cx, cy, r, 150, width=w)
    for a in (-140, -20, 100):
        rings.arc(cx, cy, 41, a, a + 55, 1.6, 230)
    for i in range(24):
        rings.line([polar(cx, cy, 35.5, i * 15), polar(cx, cy, 38, i * 15)], 0.4, 180)
    rings.loop(diamond(cx, cy, 58, 58), 0.25, 70)
    canvas.alpha_composite(paint(rings.image, GOLD))

    shards = Mask(W, px=height)
    for _ in range(26):
        x, y = rng.uniform(W * 0.28, W), rng.uniform(0, 100)
        if math.hypot(x - cx, y - cy) < 38:
            continue
        r, a = rng.uniform(1, 5), rng.uniform(0, 360)
        shards.poly([polar(x, y, r, a), polar(x, y, r * 0.35, a + 110), polar(x, y, r * 0.8, a + 190), polar(x, y, r * 0.3, a + 280)],
                    int(rng.uniform(70, 210)))
    canvas.alpha_composite(paint(shards.image, mix(accent, IVORY, 0.35)))

    sym = Mask(px=height)
    symbol(sym)
    side = round(size[1] * scale)
    mask = Image.new("L", size, 0)
    mask.paste(sym.image.resize((side, side), Image.LANCZOS), (round(cx * base.k) - side // 2, round(cy * base.k) - side // 2))
    glow(canvas, mask, accent, size[1] * 0.04, 1.6)
    canvas.alpha_composite(paint(ImageChops.offset(mask, round(size[1] * 0.012), round(size[1] * 0.02)), mix(accent, (0, 0, 0), 0.6)))
    canvas.alpha_composite(paint(mask, gradient(size, (255, 250, 236), GOLD)))
    return canvas.convert("RGB").resize((width, height), Image.LANCZOS)


ACTIVITIES = {
    "alerts": s_alerts, "arbitration": s_arbitration, "archon-hunt": s_archon, "baro-ki-teer": s_trader,
    "construction-progress": s_construction, "cycles": s_cycles, "events": s_events, "fissures": s_fissures, "invasions": s_invasions,
    "market": s_market, "news": s_news, "nightwave": s_nightwave, "sentient-outpost": s_outpost, "simaris": s_simaris,
    "sortie": s_sortie, "steel-path": s_steelpath, "void-trader": s_deals,
}

CATEGORIES = {
    "warframes": (s_warframes, CYAN), "primary": (s_primary, RED), "secondary": (s_secondary, AMBER), "melee": (s_melee, VIOLET),
    "archwing": (s_archwing, BLUE), "arch-gun": (s_archgun, BLUE), "arch-melee": (s_archmelee, BLUE),
    "sentinels": (s_sentinels, CYAN), "sentinelweapons": (s_sentinelweapons, CYAN), "pets": (s_pets, GREEN),
    "mods": (s_mods, BLUE), "arcanes": (s_arcanes, VIOLET), "relics": (s_relics, AMBER), "resources": (s_resources, AMBER),
    "fish": (s_fish, CYAN), "quests": (s_quests, VIOLET), "node": (s_node, GREEN), "enemy": (s_enemy, RED),
    "railjack": (s_railjack, BLUE), "gear": (s_gear, GREEN), "misc": (s_gear, GREEN), "skins": (s_skins, RED),
    "sigils": (s_sigils, VIOLET), "glyphs": (s_glyphs, CYAN), "ability": (s_ability, CYAN), "item": (s_item, AMBER),
}

# file: (symbol, width, accent, second accent, seed, symbol position, symbol size)
BANNERS = {
    "sections/nightwave.jpg": (s_nightwave, 1280, (224, 62, 74), (70, 90, 210), 7, (0.53, 0.31), 0.42),
    "sections/baro-ki-teer.png": (s_trader, 1920, (214, 160, 62), (40, 150, 160), 11, (0.68, 0.48), 0.48),
    "sections/news.jpg": (s_news, 1280, (210, 150, 70), (60, 120, 200), 5, (0.72, 0.5), 0.46),
    "sections/events.png": (s_events, 1536, (64, 170, 220), (140, 90, 230), 3, (0.76, 0.5), 0.46),
}

KINDS = {"daily": s_daily, "weekly": s_weekly, "elite-weekly": s_elite}


def main():
    def save(image, path, **options):
        target = PUBLIC / path
        target.parent.mkdir(parents=True, exist_ok=True)
        image.save(target, optimize=True, **options)

    for name, symbol in ACTIVITIES.items():
        save(activity(symbol), f"activities/{name}.png")
    for name, (symbol, accent) in CATEGORIES.items():
        save(category(symbol, accent), f"codex/{name}.png")
    for path, (symbol, *look) in BANNERS.items():
        save(banner(symbol, *look), path, **({"quality": 88} if path.endswith(".jpg") else {}))
    for name, symbol in KINDS.items():
        save(emblem(symbol), f"nightwave/{name}.png")
    # Released apps ask for one picture per challenge name; they all get the neutral mark. New challenges need no file.
    neutral = emblem(s_nightwave)
    for old in (PUBLIC / "nightwave").glob("*.png"):
        if old.stem not in KINDS:
            save(neutral, f"nightwave/{old.name}")
    # Currency icons.
    save(category(lambda m: (m.loop(ngon(50, 50, 40, 8), 8), m.poly(diamond(50, 50, 14, 22))), AMBER, 100), "icons/credits.png")
    save(category(lambda m: (m.poly(ngon(50, 50, 44, 6)), m.loop(ngon(50, 50, 28, 6), 5, 0), m.poly(star(50, 50, 18, 6, 4), 0)), CYAN, 100),
         "icons/platinum.png")


if __name__ == "__main__":
    main()
