"""Draws the 16x16 textures of Hexed and Charmed Soil and the two Blackout Glasses (original pixel art for
Create: Mint & Machine).

    python3 tools/soil_textures.py src/main/resources/assets/mintmachine_magic/textures/block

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


# Hexed Soil: ashen violet soil, bone flecks, smouldering cracks on top
D = [hexc(c) for c in ('#231b27', '#2e2433', '#3a2e40', '#46384c', '#544559')]
BONE = hexc('#cfc6b4')
BONE_SHADE = hexc('#9e9585')
EMBER = hexc('#b4462b')
EMBER_HOT = hexc('#e8823f')
ASH = hexc('#6d6672')


def hexed_side():
    px, rnd = soil(4101, D[:4], (2, 4, 4, 2), [(D[0], 5, 4), (D[3], 4, 3)])
    for x, y in ((3, 4), (11, 9), (6, 13)):
        px[y][x] = BONE
        px[y][x + 1] = BONE_SHADE
    for x, y in ((13, 3), (2, 10), (9, 6)):
        px[y][x] = EMBER
    return px


def hexed_top():
    px, rnd = soil(4102, D, (2, 4, 4, 3, 1), [(D[0], 6, 5), (ASH, 5, 3)])
    crack = [(2, 3), (3, 4), (4, 4), (5, 5), (6, 6), (6, 7), (7, 8), (8, 8), (9, 9), (10, 9), (11, 10),
             (12, 11), (8, 7), (9, 6), (10, 5), (11, 5), (12, 4), (4, 11), (5, 12), (6, 12), (7, 13)]
    for i, (x, y) in enumerate(crack):
        px[y][x] = EMBER_HOT if i % 4 == 1 else EMBER
    for x, y in ((13, 13), (2, 8)):
        px[y][x] = BONE
        px[y + 1][x] = BONE_SHADE
    return px


# Charmed Soil: warm loam with pebbles, moss and roots along the top edge, clover and flowers on top
L = [hexc(c) for c in ('#4a2f1b', '#5b3b22', '#6e4a2b', '#845a34')]
PEBBLE = hexc('#a9845a')
G = [hexc(c) for c in ('#3f7428', '#55923a', '#74b44a', '#96cf62')]
PINK = hexc('#ea8fbb')
YELLOW = hexc('#f3d24c')


def charmed_bottom():
    px, rnd = soil(4201, L, (2, 4, 4, 2), [(L[0], 4, 4), (L[3], 4, 3)])
    for x, y in ((4, 3), (12, 7), (7, 12), (14, 13)):
        px[y][x] = PEBBLE
    return px


def charmed_side():
    px = charmed_bottom()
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


def charmed_top():
    px, rnd = soil(4203, L, (1, 3, 4, 3), [(L[3], 5, 3)])
    for cx, cy in ((3, 3), (11, 2), (6, 9), (13, 11), (2, 13)):
        for dx, dy, c in ((0, 0, G[3]), (1, 0, G[2]), (0, 1, G[2]), (-1, 0, G[1]), (0, -1, G[1])):
            px[(cy + dy) % N][(cx + dx) % N] = c
    for (x, y), c in (((9, 5), PINK), ((4, 12), YELLOW), ((14, 7), PINK)):
        px[y][x] = c
    for x, y in ((8, 13), (12, 15)):
        px[y][x] = PEBBLE
    return px


# Blackout Glass: a connected texture for Fusion's "pieced" layout (80x16, five 16x16 tiles), so touching blocks of
# the same glass make one window framed in lead. Tile 0: no neighbours (frame all round); 1: every neighbour (clear);
# 2: above and below (frame left and right); 3: left and right (frame top and bottom); 4: all four sides but no
# diagonals (just the frame's inside corners). Fusion builds every other case from the tiles' quarters, so a frame edge
# must look the same in every tile that has it. Cutout: every pixel is fully clear or fully solid.
CLEAR = (0, 0, 0, 0)
LEAD = hexc('#3b3f46')
LEAD_LIT = hexc('#5d626b')
LEAD_DARK = hexc('#282b31')
GLINT = hexc('#e4f3f7')
GLINT_DIM = hexc('#b9d4dc')
OBSIDIAN = [hexc(c) for c in ('#120c1b', '#1e1430', '#2c1d45', '#46306c')]


def frame_colour(reinforced, side, depth, i):
    """The frame pixel on one side ('top', 'left', 'bottom', 'right'), depth 0 (outer) or 1, i along the edge."""
    if reinforced:  # obsidian, flecked by position so every tile's copy of an edge matches
        if depth == 0:
            return OBSIDIAN[1] if (i * 7 + {'top': 1, 'left': 2, 'bottom': 3, 'right': 4}[side]) % 5 == 0 else OBSIDIAN[0]
        return OBSIDIAN[3] if (i * 5 + {'top': 3, 'left': 1, 'bottom': 4, 'right': 2}[side]) % 6 == 0 else OBSIDIAN[2]
    if depth == 1:
        return LEAD
    return LEAD_LIT if side in ('top', 'left') else LEAD_DARK


def glass_tile(reinforced, top, left, bottom, right, corners):
    """One 16x16 tile; top/left/bottom/right: draw that frame edge; corners: draw the inside corner squares."""
    px = [[CLEAR] * N for _ in range(N)]
    x0, y0 = 3, 3  # a short diagonal glint in the top left of every block
    px[y0][x0 + 1] = GLINT
    px[y0 + 1][x0] = GLINT
    px[y0 + 2][x0] = GLINT_DIM
    for i in range(N):
        for d in (0, 1):
            if top:
                px[d][i] = frame_colour(reinforced, 'top', d, i)
            if bottom:
                px[N - 1 - d][i] = frame_colour(reinforced, 'bottom', d, i)
    for i in range(N):
        for d in (0, 1):
            if left and not ((top and i <= d) or (bottom and i >= N - 1 - d)):
                px[i][d] = frame_colour(reinforced, 'left', d, i)
            if right and not ((top and i <= d) or (bottom and i >= N - 1 - d)):
                px[i][N - 1 - d] = frame_colour(reinforced, 'right', d, i)
    if corners:  # where two framed neighbours meet round a missing diagonal one
        inner = OBSIDIAN[2] if reinforced else LEAD
        outer = OBSIDIAN[0] if reinforced else LEAD_DARK
        for cx, cy in ((0, 0), (N - 2, 0), (0, N - 2), (N - 2, N - 2)):
            for dx in (0, 1):
                for dy in (0, 1):
                    px[cy + dy][cx + dx] = inner
            px[cy + (0 if cy == 0 else 1)][cx + (0 if cx == 0 else 1)] = outer
    return px


def blackout_glass(reinforced=False):
    """The 80x16 pieced sheet, as rows of pixels."""
    tiles = [glass_tile(reinforced, True, True, True, True, False),
             glass_tile(reinforced, False, False, False, False, False),
             glass_tile(reinforced, False, True, False, True, False),
             glass_tile(reinforced, True, False, True, False, False),
             glass_tile(reinforced, False, False, False, False, True)]
    return [sum((t[y] for t in tiles), []) for y in range(N)]


def save_sheet(px, path, layout):
    img = Image.new('RGBA', (len(px[0]), len(px)))
    for y, row in enumerate(px):
        for x, c in enumerate(row):
            img.putpixel((x, y), c)
    img.save(path)
    Path(str(path) + '.mcmeta').write_text('{\n  "fusion": {\n    "type": "connecting",\n    "layout": "%s"\n  }\n}\n'
                                           % layout)


def main(out):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    save(hexed_side(), out / 'hexed_soil.png')
    save(hexed_top(), out / 'hexed_soil_top.png')
    save(charmed_side(), out / 'charmed_soil.png')
    save(charmed_top(), out / 'charmed_soil_top.png')
    save(charmed_bottom(), out / 'charmed_soil_bottom.png')
    save_sheet(blackout_glass(), out / 'blackout_glass.png', 'pieced')
    save_sheet(blackout_glass(reinforced=True), out / 'reinforced_blackout_glass.png', 'pieced')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/mintmachine_magic/textures/block')
