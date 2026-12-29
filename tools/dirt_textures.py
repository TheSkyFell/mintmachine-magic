"""Draws the 16x16 textures of Dreadful and Delightful Dirt (original pixel art for Create: Mint & Machine).

    python3 tools/dirt_textures.py src/main/resources/assets/mintmachine_magic/textures/block

Deterministic: the same seeds give the same pixels.
"""
import random
import sys
from pathlib import Path

from PIL import Image

N = 16


def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def soil(seed, shades, weights, clumps):
    """A soil field: shades picked by weight, then a few soft clumps of the darkest and lightest shade."""
    rnd = random.Random(seed)
    px = [[rnd.choices(shades, weights)[0] for _ in range(N)] for _ in range(N)]
    for shade, count, size in clumps:
        for _ in range(count):
            x, y = rnd.randrange(N), rnd.randrange(N)
            for _ in range(size):
                px[y % N][x % N] = shade
                x += rnd.choice((-1, 0, 1))
                y += rnd.choice((-1, 0, 1))
    return px, rnd


def specks(px, rnd, colour, count, avoid=()):
    for _ in range(count):
        x, y = rnd.randrange(N), rnd.randrange(N)
        if (x, y) not in avoid:
            px[y][x] = colour


def save(px, path):
    img = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            img.putpixel((x, y), px[y][x])
    img.save(path)


# Dreadful Dirt: ashen violet soil, bone flecks, smouldering cracks on top
D = [hexc(c) for c in ('#231b27', '#2e2433', '#3a2e40', '#46384c', '#544559')]
BONE = hexc('#cfc6b4')
BONE_SHADE = hexc('#9e9585')
EMBER = hexc('#b4462b')
EMBER_HOT = hexc('#e8823f')
ASH = hexc('#6d6672')


def dreadful_side():
    px, rnd = soil(4101, D[:4], (2, 4, 4, 2), [(D[0], 5, 4), (D[3], 4, 3)])
    for x, y in ((3, 4), (11, 9), (6, 13)):
        px[y][x] = BONE
        px[y][x + 1] = BONE_SHADE
    for x, y in ((13, 3), (2, 10), (9, 6)):
        px[y][x] = EMBER
    return px


def dreadful_top():
    px, rnd = soil(4102, D, (2, 4, 4, 3, 1), [(D[0], 6, 5), (ASH, 5, 3)])
    crack = [(2, 3), (3, 4), (4, 4), (5, 5), (6, 6), (6, 7), (7, 8), (8, 8), (9, 9), (10, 9), (11, 10),
             (12, 11), (8, 7), (9, 6), (10, 5), (11, 5), (12, 4), (4, 11), (5, 12), (6, 12), (7, 13)]
    for i, (x, y) in enumerate(crack):
        px[y][x] = EMBER_HOT if i % 4 == 1 else EMBER
    for x, y in ((13, 13), (2, 8)):
        px[y][x] = BONE
        px[y + 1][x] = BONE_SHADE
    return px


# Delightful Dirt: warm loam with pebbles, moss and roots along the top edge, clover and flowers on top
L = [hexc(c) for c in ('#4a2f1b', '#5b3b22', '#6e4a2b', '#845a34')]
PEBBLE = hexc('#a9845a')
G = [hexc(c) for c in ('#3f7428', '#55923a', '#74b44a', '#96cf62')]
PINK = hexc('#ea8fbb')
YELLOW = hexc('#f3d24c')


def delightful_bottom():
    px, rnd = soil(4201, L, (2, 4, 4, 2), [(L[0], 4, 4), (L[3], 4, 3)])
    for x, y in ((4, 3), (12, 7), (7, 12), (14, 13)):
        px[y][x] = PEBBLE
    return px


def delightful_side():
    px = delightful_bottom()
    rnd = random.Random(4202)
    depth = [rnd.choice((1, 2, 2, 3)) for _ in range(N)]
    for x in range(N):
        for y in range(depth[x]):
            px[y][x] = G[2] if y == 0 else G[1]
        if depth[x] == 3 and x % 3 == 0:
            px[3][x] = G[0]
    for x in (2, 9, 13):
        px[depth[x]][x] = hexc('#7a5a3a')
        px[depth[x] + 1][x] = hexc('#6a4b2e')
    return px


def delightful_top():
    px, rnd = soil(4203, L, (1, 3, 4, 3), [(L[3], 5, 3)])
    for cx, cy in ((3, 3), (11, 2), (6, 9), (13, 11), (2, 13)):
        for dx, dy, c in ((0, 0, G[3]), (1, 0, G[2]), (0, 1, G[2]), (-1, 0, G[1]), (0, -1, G[1])):
            px[(cy + dy) % N][(cx + dx) % N] = c
    for (x, y), c in (((9, 5), PINK), ((4, 12), YELLOW), ((14, 7), PINK)):
        px[y][x] = c
    for x, y in ((8, 13), (12, 15)):
        px[y][x] = PEBBLE
    return px


def main(out):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    save(dreadful_side(), out / 'dreadful_dirt.png')
    save(dreadful_top(), out / 'dreadful_dirt_top.png')
    save(delightful_side(), out / 'delightful_dirt.png')
    save(delightful_top(), out / 'delightful_dirt_top.png')
    save(delightful_bottom(), out / 'delightful_dirt_bottom.png')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/mintmachine_magic/textures/block')
