#!/usr/bin/env python3
"""Build the DaySurplus launcher-icon assets from one source illustration.

Why this script exists
----------------------
Android adaptive icons (API 26+) draw a ``foreground`` layer onto a 108x108dp
canvas and then apply an OEM mask (circle, squircle, rounded square, ...). Only
the central ~66dp is guaranteed to remain visible, so any artwork that runs
edge-to-edge loses its outer ring - which is exactly what happened to the
original "DAY SURPLUS" bitmap: the title text and the corner badges were cut off.

This script removes that class of defect deterministically:

1. paints over the generator watermark in the bottom-right corner,
2. locates the illustration's subject and re-centres it,
3. scales the subject so it fits inside the mask safe zone with margin,
4. emits the adaptive ``foreground`` layer and the API<26 ``ic_launcher``
   (rounded corners) / ``ic_launcher_round`` (circle) bitmaps at every density.

The adaptive ``background`` layer is a flat brand green
(``res/drawable/ic_launcher_background.xml``) matching the illustration, so the
mask never reveals a mismatched plate.

Usage
-----
    python build-launcher-icons.py

Both paths default to this repository (the sibling ``launcher-icon-source.jpg``
and ``app/src/main/res``), so the command needs no arguments. Override them with
``--source`` / ``--res`` to regenerate for another checkout.
"""

from __future__ import annotations

import argparse
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

#: Density bucket -> scale factor of one dp.
DENSITIES: dict[str, float] = {
    "mdpi": 1.0,
    "hdpi": 1.5,
    "xhdpi": 2.0,
    "xxhdpi": 3.0,
    "xxxhdpi": 4.0,
}

#: Fraction of the 108dp canvas the subject may occupy on an adaptive foreground.
#: The mask guarantees only the central ~61%, so 0.56 leaves a safety margin.
ADAPTIVE_SUBJECT_FRACTION = 0.56

#: The API<26 legacy bitmaps are not masked, so the subject can be larger.
LEGACY_SUBJECT_FRACTION = 0.74

#: Corner radius of the legacy rounded-square bitmap, as a fraction of its size.
LEGACY_CORNER_FRACTION = 0.20

#: Corner region (right/bottom fraction) that holds the generator watermark.
WATERMARK_FRACTION = (0.74, 0.93)


def _background_colour(image: Image.Image) -> tuple[int, int, int]:
    """Return the median colour of the image's outer ring."""
    arr = np.asarray(image.convert("RGB"), dtype=int)
    ring = np.concatenate(
        [
            arr[:8].reshape(-1, 3),
            arr[-8:].reshape(-1, 3),
            arr[:, :8].reshape(-1, 3),
            arr[:, -8:].reshape(-1, 3),
        ]
    )
    return tuple(int(v) for v in np.median(ring, axis=0))


def _remove_watermark(image: Image.Image, colour: tuple[int, int, int]) -> Image.Image:
    """Paint the generator watermark corner with the flat background colour."""
    width, height = image.size
    draw = ImageDraw.Draw(image)
    draw.rectangle(
        [
            int(width * WATERMARK_FRACTION[0]),
            int(height * WATERMARK_FRACTION[1]),
            width,
            height,
        ],
        fill=colour,
    )
    return image


def _subject_bounds(
    image: Image.Image,
    colour: tuple[int, int, int],
    tolerance: int = 45,
) -> tuple[int, int, int, int]:
    """Return the bounding box of everything that differs from the background."""
    arr = np.asarray(image.convert("RGB"), dtype=int)
    height, width = arr.shape[:2]
    mask = np.abs(arr - np.array(colour)).sum(axis=2) > tolerance
    # The watermark region is background-coloured by now; exclude it defensively.
    mask[int(height * 0.90):, int(width * 0.70):] = False
    rows, columns = np.where(mask)
    return int(columns.min()), int(rows.min()), int(columns.max()), int(rows.max())


def _compose(image: Image.Image, bounds: tuple[int, int, int, int], fraction: float) -> Image.Image:
    """Crop a centred square in which the subject occupies ``fraction`` of the side."""
    x0, y0, x1, y1 = bounds
    width, height = image.size
    centre_x, centre_y = (x0 + x1) // 2, (y0 + y1) // 2
    side = min(int(round(max(x1 - x0 + 1, y1 - y0 + 1) / fraction)), min(width, height))
    left = max(0, min(centre_x - side // 2, width - side))
    top = max(0, min(centre_y - side // 2, height - side))
    return image.crop((left, top, left + side, top + side))


def _shape_alpha(size: int, radius: int, circle: bool) -> Image.Image:
    """Return an 8-bit mask: a circle or a rounded rectangle of ``size``."""
    mask = Image.new("L", (size, size), 0)
    draw = ImageDraw.Draw(mask)
    if circle:
        draw.ellipse([0, 0, size - 1, size - 1], fill=255)
    else:
        draw.rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=255)
    return mask


def build(source: Path, res_dir: Path) -> None:
    """Write every launcher-icon density into ``res_dir``."""
    original = Image.open(source).convert("RGB")
    colour = _background_colour(original)

    cleaned = _remove_watermark(original.copy(), colour)
    bounds = _subject_bounds(cleaned, colour)

    adaptive = _compose(cleaned, bounds, ADAPTIVE_SUBJECT_FRACTION)
    legacy = _compose(cleaned, bounds, LEGACY_SUBJECT_FRACTION)

    for bucket, scale in DENSITIES.items():
        target = res_dir / f"mipmap-{bucket}"
        if not target.is_dir():
            raise FileNotFoundError(f"missing density folder: {target}")

        foreground_size = int(round(108 * scale))
        adaptive.resize((foreground_size, foreground_size), Image.LANCZOS).save(
            target / "ic_launcher_foreground.webp", quality=95, method=6
        )

        legacy_size = int(round(48 * scale))
        rounded = legacy.resize((legacy_size, legacy_size), Image.LANCZOS).convert("RGBA")
        rounded.putalpha(_shape_alpha(legacy_size, int(legacy_size * LEGACY_CORNER_FRACTION), False))
        rounded.save(target / "ic_launcher.webp", quality=95, method=6)

        circle = legacy.resize((legacy_size, legacy_size), Image.LANCZOS).convert("RGBA")
        circle.putalpha(_shape_alpha(legacy_size, 0, True))
        circle.save(target / "ic_launcher_round.webp", quality=95, method=6)


def main() -> None:
    """CLI entry point."""
    script_dir = Path(__file__).resolve().parent
    repo_root = script_dir.parent.parent
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--source",
        type=Path,
        default=script_dir / "launcher-icon-source.jpg",
        help="source illustration (default: launcher-icon-source.jpg next to this script)",
    )
    parser.add_argument(
        "--res",
        type=Path,
        default=repo_root / "app" / "src" / "main" / "res",
        help="app/src/main/res directory (default: this repository's)",
    )
    arguments = parser.parse_args()
    build(arguments.source, arguments.res)
    print(f"launcher icons written to {arguments.res}")


if __name__ == "__main__":
    main()
