"""Turn the test photographs into raw dumps the JVM unit tests can read.

Android unit tests run against the SDK stubs, which have no AWT and no ImageIO, so a test
cannot decode a PNG. The PNGs stay as the readable source of truth; this script writes a
sibling .bin next to each one: width and height as little-endian int32, then the ARGB ints.

    python3 tools/make_test_fixtures.py
"""
import os
import struct

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, os.pardir, "app", "src", "test", "resources")


def dump(png_path, bin_path):
    image = Image.open(png_path).convert("RGB")
    width, height = image.size
    pixels = image.load()
    with open(bin_path, "wb") as out:
        out.write(struct.pack("<ii", width, height))
        for y in range(height):
            for x in range(width):
                r, g, b = pixels[x, y]
                out.write(struct.pack("<I", (0xFF << 24) | (r << 16) | (g << 8) | b))
    print("wrote", os.path.basename(bin_path), width, "x", height)


def main():
    for name in os.listdir(RES):
        if not name.endswith(".png"):
            continue
        dump(os.path.join(RES, name), os.path.join(RES, name[:-4] + ".bin"))


if __name__ == "__main__":
    main()
