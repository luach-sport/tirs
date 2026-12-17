"""Draws טיר'ס's icon (a yeshiva building with signal waves over it) in every size Android and the app need.
Run once from the repo root: python3 scripts/make-icons.py  (needs: pip install cairocffi)."""
import math
import os
import cairocffi as cairo

BLUE = (0x1F / 255, 0x4E / 255, 0x8C / 255)
BLUE_DARK = (0x16 / 255, 0x3A / 255, 0x6B / 255)
CREAM = (0xF6 / 255, 0xEE / 255, 0xDC / 255)
GOLD = (0xE8 / 255, 0xB9 / 255, 0x4A / 255)


def building(cr, s, fill, window, cut_windows=False):
    """The yeshiva in a 100x100 box scaled by s: pediment roof, four columns-windows, arched door, steps."""
    cr.save()
    cr.scale(s / 100, s / 100)
    # body
    cr.set_source_rgb(*fill)
    cr.rectangle(24, 48, 52, 32)
    cr.fill()
    # roof (pediment)
    cr.move_to(19, 49)
    cr.line_to(50, 30)
    cr.line_to(81, 49)
    cr.close_path()
    cr.fill()
    # steps
    cr.rectangle(20, 80, 60, 4)
    cr.fill()
    cr.rectangle(16, 84, 68, 4)
    cr.fill()
    # windows (arched) and door
    if cut_windows:
        cr.set_operator(cairo.OPERATOR_CLEAR)
    else:
        cr.set_source_rgb(*window)

    def arch(x, y, w, h):
        r = w / 2
        cr.move_to(x, y + h)
        cr.line_to(x, y + r)
        cr.arc(x + r, y + r, r, math.pi, 2 * math.pi)
        cr.line_to(x + w, y + h)
        cr.close_path()
        cr.fill()

    arch(29, 55, 7, 15)
    arch(38.5, 55, 7, 15)
    arch(54.5, 55, 7, 15)
    arch(64, 55, 7, 15)
    arch(46, 62, 8, 18)          # door
    cr.arc(50, 42.5, 3.2, 0, 2 * math.pi)   # round window in the roof
    cr.fill()
    cr.set_operator(cairo.OPERATOR_OVER)
    cr.restore()


def waves(cr, s, color, width):
    cr.save()
    cr.scale(s / 100, s / 100)
    cr.set_source_rgb(*color)
    cr.set_line_width(width)
    cr.set_line_cap(cairo.LINE_CAP_ROUND)
    for r in (8, 14):
        cr.arc(50, 27, r, math.radians(215), math.radians(325))
        cr.stroke()
    cr.arc(50, 27, 2.4, 0, 2 * math.pi)
    cr.fill()
    cr.restore()


def full_icon(size, round_=False):
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, size, size)
    cr = cairo.Context(surf)
    if round_:
        cr.arc(size / 2, size / 2, size / 2, 0, 2 * math.pi)
    else:
        r = size * 0.18
        cr.new_sub_path()
        cr.arc(size - r, r, r, -math.pi / 2, 0)
        cr.arc(size - r, size - r, r, 0, math.pi / 2)
        cr.arc(r, size - r, r, math.pi / 2, math.pi)
        cr.arc(r, r, r, math.pi, 3 * math.pi / 2)
        cr.close_path()
    cr.clip()
    g = cairo.LinearGradient(0, 0, 0, size)
    g.add_color_stop_rgb(0, *BLUE)
    g.add_color_stop_rgb(1, *BLUE_DARK)
    cr.set_source(g)
    cr.paint()
    cr.save()
    cr.translate(size * 0.06, size * 0.04)
    building(cr, size * 0.88, CREAM, BLUE_DARK)
    waves(cr, size * 0.88, GOLD, 3.2)
    cr.restore()
    return surf


def foreground(size):
    """Adaptive icon layer: 108dp with the art in the middle 66dp."""
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, size, size)
    cr = cairo.Context(surf)
    k = size * 0.68
    cr.translate((size - k) / 2, (size - k) / 2 + size * 0.01)
    building(cr, k, CREAM, BLUE_DARK)
    waves(cr, k, GOLD, 3.2)
    return surf


def status(size):
    """Notification icon: white on transparent only."""
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, size, size)
    cr = cairo.Context(surf)
    cr.translate(-size * 0.02, size * 0.02)
    building(cr, size * 1.04, (1, 1, 1), (1, 1, 1), cut_windows=True)
    waves(cr, size * 1.04, (1, 1, 1), 5)
    return surf


def save(surf, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    surf.write_to_png(path)


dens = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}
for d, f in dens.items():
    save(full_icon(int(48 * f)), f'android-res/mipmap-{d}/ic_launcher.png')
    save(full_icon(int(48 * f), True), f'android-res/mipmap-{d}/ic_launcher_round.png')
    save(foreground(int(108 * f)), f'android-res/mipmap-{d}/ic_launcher_foreground.png')
    save(status(int(24 * f)), f'android-res/drawable-{d}/ic_stat_tirs.png')
save(full_icon(192), 'www/icon.png')
save(full_icon(512), 'www/icon-512.png')

os.makedirs('android-res/mipmap-anydpi-v26', exist_ok=True)
for n in ('ic_launcher', 'ic_launcher_round'):
    with open(f'android-res/mipmap-anydpi-v26/{n}.xml', 'w') as fh:
        fh.write('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                 '    <background android:drawable="@color/ic_launcher_background"/>\n'
                 '    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>\n</adaptive-icon>\n')
os.makedirs('android-res/values', exist_ok=True)
with open('android-res/values/ic_launcher_background.xml', 'w') as fh:
    fh.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#1F4E8C</color>\n</resources>\n')
print('icons done')
