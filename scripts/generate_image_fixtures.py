#!/usr/bin/env python3
"""Generate the bundled PNG fixtures used by the debug image-loading sample.

The images are pre-loaded into the ReaderImageStore cache by SampleImageFixtures so the
"sample-inbox-images" debug article renders images without any network request. Patterns are
pure black on white (e-ink friendly, ADR-0012) and labeled with their real pixel dimensions
so aspect-ratio repagination (ADR-0024) is visible on device.

Usage:
    python3 scripts/generate_image_fixtures.py
"""

import pathlib

from PIL import Image, ImageDraw, ImageFont

OUT_DIR = (
    pathlib.Path(__file__).resolve().parent.parent
    / "app/src/testFixtures/resources/images"
)

FIXTURES = [
    # (filename, width, height, orientation of the stripe pattern)
    ("wide.png", 800, 400, "horizontal"),
    ("tall.png", 400, 800, "vertical"),
]

STRIPE_PX = 40
BORDER_PX = 8


def generate(filename: str, width: int, height: int, orientation: str) -> None:
    image = Image.new("L", (width, height), color=255)
    draw = ImageDraw.Draw(image)

    if orientation == "horizontal":
        for y in range(BORDER_PX, height - BORDER_PX, STRIPE_PX * 2):
            draw.rectangle([BORDER_PX, y, width - BORDER_PX, y + STRIPE_PX], fill=0)
    else:
        for x in range(BORDER_PX, width - BORDER_PX, STRIPE_PX * 2):
            draw.rectangle([x, BORDER_PX, x + STRIPE_PX, height - BORDER_PX], fill=0)

    # No outer border drawn into the fixture: any frame seen on device comes from the
    # app (placeholder border), so border behavior is verifiable in screenshots.

    label = f"{width}x{height}"
    try:
        font = ImageFont.load_default(size=48)
    except TypeError:  # Pillow < 10.1
        font = ImageFont.load_default()
    bbox = draw.textbbox((0, 0), label, font=font)
    text_w, text_h = bbox[2] - bbox[0], bbox[3] - bbox[1]
    # White plate behind the label so it stays readable over the stripes.
    plate = [ (width - text_w) // 2 - 16, (height - text_h) // 2 - 16,
              (width + text_w) // 2 + 16, (height + text_h) // 2 + 16 ]
    draw.rectangle(plate, fill=255, outline=0, width=4)
    draw.text(
        ((width - text_w) // 2, (height - text_h) // 2 - bbox[1]),
        label,
        fill=0,
        font=font,
    )

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    image.save(OUT_DIR / filename, format="PNG")
    print(f"wrote {OUT_DIR / filename} ({width}x{height})")


if __name__ == "__main__":
    for fixture in FIXTURES:
        generate(*fixture)
