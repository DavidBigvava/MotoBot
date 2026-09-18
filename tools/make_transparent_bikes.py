from PIL import Image
from pathlib import Path

assets = Path(r"C:\Users\Davit_Bigvava\.cursor\projects\c-Users-Davit-Bigvava-OneDrive-Desktop-Step-nut-treiler-step-nut-ride-volume\assets")
out_dir = Path(r"c:\Users\Davit_Bigvava\OneDrive\Desktop\Step_nut\treiler_step_nut\ride-volume\app\src\main\res\drawable")
out_dir.mkdir(parents=True, exist_ok=True)

mapping = {
    "honda_smart_125.png": "bike_honda_smart_125.png",
    "kawasaki_ninja_400.png": "bike_kawasaki_ninja_400.png",
}


def make_transparent(src: Path, dst: Path) -> None:
    im = Image.open(src).convert("RGBA")
    pixels = im.load()
    w, h = im.size
    corners = [pixels[0, 0], pixels[w - 1, 0], pixels[0, h - 1], pixels[w - 1, h - 1]]
    br = sum(c[0] for c in corners) // 4
    bg = sum(c[1] for c in corners) // 4
    bb = sum(c[2] for c in corners) // 4
    for y in range(h):
        for x in range(w):
            r, g, b, a = pixels[x, y]
            dist = abs(r - br) + abs(g - bg) + abs(b - bb)
            whiteish = r > 245 and g > 245 and b > 245
            if dist < 55 or whiteish:
                pixels[x, y] = (r, g, b, 0)
            elif dist < 90:
                alpha = int(255 * (dist - 55) / 35)
                pixels[x, y] = (r, g, b, min(a, alpha))
    bbox = im.getbbox()
    if bbox:
        im = im.crop(bbox)
    im.save(dst, "PNG")
    print(f"saved {dst.name} size={im.size}")


for src_name, dst_name in mapping.items():
    src = assets / src_name
    if not src.exists():
        print("missing", src_name)
        print("available", [p.name for p in sorted(assets.glob('*.png'), key=lambda p: p.stat().st_mtime, reverse=True)[:8]])
        continue
    make_transparent(src, out_dir / dst_name)
