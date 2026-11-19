"""Extract the pixel sprites from the two reference sheets (requires Pillow)."""
from collections import deque
from pathlib import Path

from PIL import Image

design = Path(__file__).resolve().parent
main = Image.open(design / "pixel-reference.png").convert("RGB")
seasons = Image.open(design / "season-reference.png").convert("RGB")
atlas = Image.new("RGBA", (96, 68))


def cut(sheet, box, size):
    # Coordinates are measured against 900-pixel-wide copies of both sheets.
    source_box = tuple(round(value * sheet.width / 900) for value in box)
    sprite = sheet.crop(source_box).resize(size, Image.Resampling.NEAREST).convert("RGBA")
    width, height = sprite.size
    border = deque((x, y) for x in range(width) for y in (0, height - 1))
    border.extend((x, y) for y in range(height) for x in (0, width - 1))
    while border:
        x, y = border.popleft()
        if not (0 <= x < width and 0 <= y < height):
            continue
        r, g, b, a = sprite.getpixel((x, y))
        if a == 0 or min(r, g, b) < 218 or max(r, g, b) - min(r, g, b) > 27:
            continue
        sprite.putpixel((x, y), (0, 0, 0, 0))
        border.extend(((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)))
    return sprite


atlas.paste(cut(main, (110, 81, 196, 167), (15, 15)), (0, 0))
atlas.paste(cut(main, (210, 101, 287, 145), (14, 8)), (16, 0))
atlas.paste(cut(main, (75, 183, 143, 246), (12, 11)), (32, 0))
atlas.paste(cut(main, (74, 283, 141, 349), (12, 12)), (48, 0))
atlas.paste(cut(seasons, (120, 326, 153, 359), (14, 14)), (64, 0))
atlas.paste(cut(seasons, (102, 388, 121, 407), (7, 7)), (80, 0))

# The rightmost stretch of each strip has tufts without flowers. Use it as
# the repeating center and keep the original right edge as the moving cap.
strips = (
    (273, 313, 416, 339),
    (273, 344, 416, 370),
    (273, 375, 416, 401),
    (273, 406, 416, 432),
)
for index, box in enumerate(strips):
    strip = cut(seasons, box, (72, 13))
    if index < 2:
        center = strip.crop((53, 0, 66, 13))
        strip.paste(center, (7, 0))
        strip.paste(center, (20, 0))
        strip.paste(center, (33, 0))
        strip.paste(center.crop((0, 0, 7, 13)), (46, 0))
    atlas.paste(strip, (0, 16 + (3 - index) * 13))

atlas.save(design.parent / "app/src/main/res/drawable-nodpi/season_atlas.png")
