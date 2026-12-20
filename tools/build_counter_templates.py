"""Extract the counter glyphs 1, 0 and 4 from supplied screenshots (Pillow)."""
import argparse
from pathlib import Path
from PIL import Image


def glyphs(image):
    image = image.convert('RGB')
    cx = image.width / 2 - 12 * image.height / 1260
    scale = image.height / 1260
    pixels = set()
    for y in range(49):
        for x in range(64):
            r, g, b = image.getpixel((round(cx + (x - 950) * scale), round((y + 432) * scale)))
            if r > 125 and 55 < g < 160 and r > g * 1.3 and g > b * 1.35:
                pixels.add((x, y))
    columns = [x for x in range(64) if any((x, y) in pixels for y in range(49))]
    groups = []
    for x in columns:
        if not groups or x - groups[-1][-1] > 2:
            groups.append([])
        groups[-1].append(x)
    result = []
    for group in groups:
        left, right = group[0], group[-1]
        ys = [y for x, y in pixels if left <= x <= right]
        top, bottom = min(ys), max(ys)
        mask = ''.join('1' if (left + int((u + .5) * (right-left+1) / 16),
                              top + int((v + .5) * (bottom-top+1) / 24)) in pixels else '0'
                       for v in range(24) for u in range(16))
        result.append((right-left+1, bottom-top+1, mask))
    return result


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--ten', required=True, type=Path)
    parser.add_argument('--four', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    ten, four = glyphs(Image.open(args.ten)), glyphs(Image.open(args.four))
    if len(ten) != 2 or len(four) != 1:
        raise SystemExit('Expected counters 10 and 4')
    args.output.write_text('# width height mask, 16x24\n' + ''.join(
        f'{label}:{w}:{h}:{mask}\n' for label, (w, h, mask) in zip((1, 0, 4), ten + four)), encoding='ascii')
