"""Build fixed digit masks from the supplied event screenshot (requires Pillow)."""
from pathlib import Path
import argparse
from PIL import Image


def gold(pixel):
    r, g, b = pixel[:3]
    return r > 120 and g > 72 and r * 100 > g * 105 and g * 100 > b * 135


def feature(image, x, y, size):
    bits = []
    for v in range(24):
        for u in range(24):
            px = int(x + size * (.15 + .70 * (u + .5) / 24) + .5)
            py = int(y + size * (.15 + .70 * (v + .5) / 24) + .5)
            bits.append('1' if gold(image.getpixel((px, py))) else '0')
    return ''.join(bits)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('screenshot', type=Path)
    parser.add_argument('--output', type=Path, default=Path(__file__).resolve().parents[1] /
                        'android/app/src/main/assets/minehelper/digits.txt')
    parser.add_argument('--append-digit', nargs=4, type=int, metavar=('DIGIT', 'LEFT', 'TOP', 'SIZE'),
                        help='Append a sample from any screenshot using its cell bounds in pixels.')
    args = parser.parse_args()
    image = Image.open(args.screenshot).convert('RGB')
    if args.append_digit:
        digit, x, y, size = args.append_digit
        if not (1 <= digit <= 8 and size > 0 and x >= 0 and y >= 0 and
                x + size <= image.width and y + size <= image.height and args.output.exists()):
            raise SystemExit('Invalid sample bounds or missing output file.')
        with args.output.open('a', encoding='ascii') as output:
            output.write(f'{digit}:{feature(image, x, y, size)}\n')
        return
    if image.size != (2800, 1260):
        raise SystemExit('The reference screenshot must be 2800 by 1260 pixels.')
    # Complete cells in Screenshot_20261201_224029.jpg, indexed by visible row and column.
    samples = {1: [(0, 0), (0, 1), (0, 3), (0, 4), (0, 5), (0, 8), (1, 2), (2, 2), (3, 3)],
               2: [(0, 2), (0, 7), (1, 4), (2, 3), (3, 6), (3, 7)],
               3: [(1, 5), (3, 5)], 4: [(1, 6)]}
    lines = ['# 24x24 gold masks, extracted from supplied screenshot']
    for digit, cells in samples.items():
        for row, col in cells:
            x, y, size = 621 + col * 147, 260 + row * 147, 147
            lines.append(f'{digit}:{feature(image, x, y, size)}')
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text('\n'.join(lines) + '\n', encoding='ascii')


if __name__ == '__main__':
    main()
