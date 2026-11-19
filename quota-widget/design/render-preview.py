"""Convert the JVM renderer's ARGB preview reports to Android picker PNGs."""

from pathlib import Path
import struct
import zlib

app = Path(__file__).resolve().parents[1] / "app"
def chunk(name, data):
    return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name + data))


def convert(report_name, image_name):
    report = (app / "build/reports" / report_name).read_bytes()
    width, height = struct.unpack_from(">II", report)
    pixels = memoryview(report)[8:]
    if len(pixels) != width * height * 4:
        raise ValueError(f"Invalid ARGB report size: {report_name}")

    scanlines = bytearray()
    for y in range(height):
        scanlines.append(0)  # PNG scanline filter: none
        for x in range(width):
            offset = (y * width + x) * 4
            scanlines.extend(pixels[offset + 1:offset + 4])
            scanlines.append(pixels[offset])

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(scanlines, 9))
    png += chunk(b"IEND", b"")
    (app / "src/main/res/drawable-nodpi" / image_name).write_bytes(png)


convert("pixel-preview.argb", "widget_preview.png")
convert("pixel-preview-wide.argb", "widget_preview_wide.png")
