#!/usr/bin/env python3
"""Genereert alle merk-assets voor de Carro carlauncher vanuit het bronlogo.

Uitvoer (idempotent, overschrijft bestaande bestanden):
  app/src/main/res/drawable-nodpi/carro_logo.png      transparant logo voor in de UI
  app/src/main/res/mipmap-*/ic_launcher*.png          app-icoon
  app/src/main/res/raw/fx_*.wav                       touch-geluiden (gesynthetiseerd)
  app/src/main/res/raw/carro_ring.wav                 Carro-beltoon (+ fx_call_connect/end)
  app/src/main/assets/bootanimation.zip               Android-bootanimatie (1280x720)
  bootlogo/ (+ app/src/main/assets/bootlogo/)          statisch opstartlogo voor het fabrieksmenu

Gebruik:  python3 tools/generate_assets.py
Vereist:  Pillow, numpy
"""
from __future__ import annotations

import io
import math
import struct
import wave
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
SRC_LOGO = ROOT / "tools" / "brand" / "carro-logo-source.png"
RES = ROOT / "app" / "src" / "main" / "res"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
BOOTLOGO = ROOT / "bootlogo"

CARRO_BLACK = (10, 10, 10)
CARRO_RED = (229, 0, 0)


# --------------------------------------------------------------------------- logo

def transparent_logo() -> Image.Image:
    """Zet het licht-op-zwart bronlogo om naar RGBA met echte transparantie.

    Alpha = helderheid boven de achtergrond; kleur wordt 'ont-premultiplied' zodat
    anti-aliasing-randen zuiver blijven op elke achtergrond.
    """
    rgb = np.asarray(Image.open(SRC_LOGO).convert("RGB")).astype(np.float64)
    bg = 15.0
    lifted = np.clip(rgb - bg, 0, None) / (255.0 - bg)
    alpha = lifted.max(axis=2)
    safe = np.where(alpha > 1e-4, alpha, 1.0)
    color = np.clip(lifted / safe[..., None], 0, 1)
    out = np.dstack([color * 255, alpha * 255]).astype(np.uint8)
    img = Image.fromarray(out, "RGBA")
    return img.crop(img.getbbox())


def scaled(img: Image.Image, factor: float) -> Image.Image:
    w, h = img.size
    return img.resize((round(w * factor), round(h * factor)), Image.LANCZOS)


def on_background(logo: Image.Image, size: tuple[int, int], logo_width: int,
                  bg=CARRO_BLACK, y_offset: int = 0) -> Image.Image:
    canvas = Image.new("RGB", size, bg)
    lg = scaled(logo, logo_width / logo.width)
    x = (size[0] - lg.width) // 2
    y = (size[1] - lg.height) // 2 + y_offset
    canvas.paste(lg, (x, y), lg)
    return canvas


# --------------------------------------------------------------------------- icon

def write_launcher_icons(logo: Image.Image) -> None:
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for name, px in densities.items():
        d = RES / f"mipmap-{name}"
        d.mkdir(parents=True, exist_ok=True)
        icon = Image.new("RGBA", (px * 4, px * 4), CARRO_BLACK + (255,))
        lg = scaled(logo, (px * 4 * 0.82) / logo.width)
        icon.paste(lg, ((icon.width - lg.width) // 2, (icon.height - lg.height) // 2), lg)
        # afgeronde hoeken (legacy icoon)
        mask = Image.new("L", icon.size, 0)
        from PIL import ImageDraw
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, icon.width - 1, icon.height - 1],
                                               radius=icon.width // 5, fill=255)
        icon.putalpha(mask)
        icon.resize((px, px), Image.LANCZOS).save(d / "ic_launcher.png", optimize=True)

        # adaptive-icon voorgrond: 108dp canvas, veilige zone 66dp
        fg_px = round(px * 108 / 48)
        fg = Image.new("RGBA", (fg_px * 4, fg_px * 4), (0, 0, 0, 0))
        lg = scaled(logo, (fg.width * 0.60) / logo.width)
        fg.paste(lg, ((fg.width - lg.width) // 2, (fg.height - lg.height) // 2), lg)
        fg.resize((fg_px, fg_px), Image.LANCZOS).save(d / "ic_launcher_foreground.png", optimize=True)


# --------------------------------------------------------------------------- sound

SR = 44100


def _write_wav(path: Path, samples: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    pcm = np.clip(samples, -1, 1)
    pcm = (pcm * 32767).astype("<i2")
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def _env(n: int, attack_ms: float, decay_ms: float) -> np.ndarray:
    t = np.arange(n) / SR * 1000.0
    a = np.clip(t / max(attack_ms, 1e-3), 0, 1)
    d = np.exp(-np.clip(t - attack_ms, 0, None) / decay_ms)
    return a * d


def write_sounds() -> None:
    rng = np.random.default_rng(7)

    # fx_tap: zachte, 'premium' klik — korte gefilterde transiënt + warme toon.
    n = int(SR * 0.060)
    t = np.arange(n) / SR
    body = np.sin(2 * math.pi * 1850 * t) * _env(n, 0.4, 9) * 0.32
    warm = np.sin(2 * math.pi * 420 * t) * _env(n, 0.8, 14) * 0.30
    noise = rng.standard_normal(n)
    noise = np.convolve(noise, np.ones(6) / 6, mode="same") * _env(n, 0.05, 1.6) * 0.22
    _write_wav(RES / "raw" / "fx_tap.wav", (body + warm + noise) * 0.55)

    # fx_open: korte opwaartse 'swoosh' + glas-achtige toon bij openen van een paneel/app.
    n = int(SR * 0.180)
    t = np.arange(n) / SR
    f = 520 + 900 * (t / t[-1]) ** 1.6
    phase = 2 * math.pi * np.cumsum(f) / SR
    tone = np.sin(phase) * _env(n, 12, 70) * 0.30
    shimmer = np.sin(phase * 2.01) * _env(n, 20, 50) * 0.10
    air = np.convolve(rng.standard_normal(n), np.ones(24) / 24, mode="same") * _env(n, 25, 45) * 0.25
    _write_wav(RES / "raw" / "fx_open.wav", (tone + shimmer + air) * 0.6)

    # fx_back: gespiegelde, lagere variant voor sluiten/terug.
    n = int(SR * 0.120)
    t = np.arange(n) / SR
    f = 980 - 500 * (t / t[-1])
    phase = 2 * math.pi * np.cumsum(f) / SR
    tone = np.sin(phase) * _env(n, 3, 40) * 0.32
    _write_wav(RES / "raw" / "fx_back.wav", tone * 0.6)

    # fx_toggle: twee heldere tikjes (aan/uit-schakelaar).
    n = int(SR * 0.090)
    t = np.arange(n) / SR
    a = np.sin(2 * math.pi * 1500 * t) * _env(n, 0.3, 7)
    b = np.zeros(n)
    off = int(SR * 0.035)
    tb = np.arange(n - off) / SR
    b[off:] = np.sin(2 * math.pi * 2250 * tb) * _env(n - off, 0.3, 9)
    _write_wav(RES / "raw" / "fx_toggle.wav", (a * 0.28 + b * 0.24) * 0.6)


def _bell(f: float, dur: float, amp: float = 1.0) -> np.ndarray:
    """Warme bel/marimba-toon: een paar boventonen die elk in hun eigen tempo uitsterven."""
    n = int(SR * dur)
    t = np.arange(n) / SR
    out = np.zeros(n)
    for mult, a, decay in ((1.0, 1.0, 900), (2.0, 0.32, 420), (3.0, 0.12, 240), (4.16, 0.05, 140), (0.5, 0.14, 650)):
        out += np.sin(2 * math.pi * f * mult * t) * _env(n, 4, decay) * a
    return out * amp


def _place(buf: np.ndarray, clip: np.ndarray, at_s: float) -> None:
    i = int(at_s * SR)
    end = min(len(buf), i + len(clip))
    buf[i:end] += clip[: end - i]


def _room(dry: np.ndarray, length_s: float = 0.45, mix: float = 0.18, seed: int = 3) -> np.ndarray:
    """Kleine 'ruimte' (galm) via FFT-convolutie met een uitstervende ruisstaart."""
    rng = np.random.default_rng(seed)
    n = int(SR * length_s)
    ir = rng.standard_normal(n) * np.exp(-np.arange(n) / (SR * length_s / 5))
    ir = np.convolve(ir, np.ones(8) / 8, mode="same")  # iets doffer
    ir /= np.sqrt(np.sum(ir ** 2))
    size = len(dry) + n
    wet = np.fft.irfft(np.fft.rfft(dry, size) * np.fft.rfft(ir, size), size)[: len(dry)]
    return dry + wet * mix


def _normalize(x: np.ndarray, peak: float) -> np.ndarray:
    return x / max(np.max(np.abs(x)), 1e-9) * peak


def write_call_sounds() -> None:
    """Eigen Carro-beltoon plus verbind- en ophanggeluid (origineel, niet nagemaakt)."""
    # carro_ring: opwaartse vraag (E5 A5 C#6 E6) en een kort antwoord (D6 C#6 A5), twee keer,
    # met stilte aan het eind zodat hij mooi herhaalt als de Bluetooth-stack hem in een lus speelt.
    E5, A5, B5, Cs6, D6, E6 = 659.26, 880.0, 987.77, 1108.73, 1174.66, 1318.51
    cycle = 3.0
    ring = np.zeros(int(SR * cycle * 2))
    for c in range(2):
        base = c * cycle
        for k, f in enumerate((E5, A5, Cs6, E6)):
            _place(ring, _bell(f, 1.4, 0.9 if k < 3 else 1.0), base + k * 0.13)
        for k, f in enumerate((D6, Cs6, A5)):
            _place(ring, _bell(f, 1.2, 0.75), base + 0.95 + k * 0.17)
        _place(ring, _bell(B5 / 2, 1.6, 0.35), base + 0.95)  # zachte grondtoon onder het antwoord
    _write_wav(RES / "raw" / "carro_ring.wav", _normalize(_room(ring), 0.85))

    # fx_call_connect: twee zachte, oplopende tikjes ('verbonden').
    n = int(SR * 0.42)
    con = np.zeros(n)
    for k, f in enumerate((1318.51, 1760.0)):
        m = int(SR * 0.22)
        t = np.arange(m) / SR
        tone = (np.sin(2 * math.pi * f * t) + 0.18 * np.sin(2 * math.pi * f * 2 * t)) * _env(m, 6, 70)
        _place(con, tone, k * 0.11)
    _write_wav(RES / "raw" / "fx_call_connect.wav", _normalize(_room(con, 0.3, 0.12), 0.55))

    # fx_call_end: drie dalende, warme tonen ('opgehangen').
    n = int(SR * 0.75)
    end = np.zeros(n)
    for k, f in enumerate((1108.73, 880.0, 659.26)):
        _place(end, _bell(f, 0.5, 1.0 - k * 0.12), k * 0.12)
    _write_wav(RES / "raw" / "fx_call_end.wav", _normalize(_room(end, 0.35, 0.14), 0.55))


# --------------------------------------------------------------------------- boot

def _ease_out_cubic(x: float) -> float:
    return 1 - (1 - x) ** 3


def _ease_in_out(x: float) -> float:
    return x * x * (3 - 2 * x)


def boot_frames(logo: Image.Image, w: int = 1280, h: int = 720):
    """Intro (eenmalig) + rustige loop totdat Android klaar is met opstarten."""
    logo_w = 520
    base_logo = scaled(logo, logo_w / logo.width)
    lx = (w - base_logo.width) // 2
    ly = (h - base_logo.height) // 2 - 10

    yy, xx = np.mgrid[0:h, 0:w]
    line_y = ly + base_logo.height + 46

    def glow_layer(intensity: float, spread: float) -> Image.Image:
        # horizontale rode lichtlijn met zachte gloed, zoals sfeerverlichting.
        dy = (yy - line_y) / spread
        dx = (xx - w / 2) / (w * 0.30)
        g = np.exp(-dy ** 2) * np.exp(-dx ** 2) * intensity
        rgb = np.zeros((h, w, 3))
        for i, c in enumerate(CARRO_RED):
            rgb[..., i] = c * g
        return rgb

    def compose(logo_alpha: float, logo_scale: float, sweep: float, glow: float,
                line_len: float) -> Image.Image:
        frame = np.zeros((h, w, 3)) + np.array(CARRO_BLACK, dtype=float)
        frame += glow_layer(glow * 0.55, 60)
        # dunne felle lijn
        half = (w * 0.22) * line_len
        band = (np.abs(yy - line_y) < 1.2) & (np.abs(xx - w / 2) < half)
        frame[band] = np.maximum(frame[band], np.array([255, 40, 40]) * min(1.0, glow * 1.4))
        img = Image.fromarray(np.clip(frame, 0, 255).astype(np.uint8), "RGB")
        if logo_alpha > 0:
            lg = scaled(base_logo, logo_scale)
            a = np.asarray(lg.split()[-1]).astype(float) / 255 * logo_alpha
            # lichtsweep over het logo
            if sweep is not None:
                gx = np.arange(lg.width)[None, :]
                gy = np.arange(lg.height)[:, None]
                pos = (sweep * (lg.width + 300)) - 150
                s = np.exp(-(((gx + gy * 0.45) - pos) / 38.0) ** 2) * 0.85
                rgb = np.asarray(lg.convert("RGB")).astype(float)
                rgb = rgb + (255 - rgb) * s[..., None] * (a[..., None] > 0)
                lg = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), "RGB")
            mask = Image.fromarray((a * 255).astype(np.uint8), "L")
            px = (w - lg.width) // 2
            py = ly + (base_logo.height - lg.height) // 2
            img.paste(lg.convert("RGB"), (px, py), mask)
        return img

    intro = []
    total = 66  # 2.2 s @ 30 fps
    for i in range(total):
        p = i / (total - 1)
        fade = _ease_out_cubic(min(1.0, p / 0.45))
        scale = 0.94 + 0.06 * _ease_out_cubic(min(1.0, p / 0.55))
        sweep = (p - 0.45) / 0.40 if 0.45 <= p <= 0.85 else None
        line = _ease_in_out(min(1.0, max(0.0, (p - 0.25) / 0.45)))
        glow = line * 0.9
        intro.append(compose(fade, scale, sweep, glow, line))

    loop = []
    n = 60  # 2 s ademende gloed
    for i in range(n):
        ph = (1 - math.cos(2 * math.pi * i / n)) / 2
        loop.append(compose(1.0, 1.0, None, 0.65 + 0.35 * ph, 1.0))
    return intro, loop


def _png_bytes(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def write_bootanimation(logo: Image.Image) -> Path:
    intro, loop = boot_frames(logo)
    ASSETS.mkdir(parents=True, exist_ok=True)
    out = ASSETS / "bootanimation.zip"
    # Android vereist een ongecomprimeerd (STORED) zip-archief.
    with zipfile.ZipFile(out, "w", compression=zipfile.ZIP_STORED) as z:
        z.writestr("desc.txt", "1280 720 30\nc 1 0 part0 #0A0A0A\np 0 0 part1 #0A0A0A\n")
        for i, f in enumerate(intro):
            z.writestr(f"part0/{i:05d}.png", _png_bytes(f))
        for i, f in enumerate(loop):
            z.writestr(f"part1/{i:05d}.png", _png_bytes(f))
    return out


def write_bootlogos(logo: Image.Image) -> None:
    BOOTLOGO.mkdir(parents=True, exist_ok=True)
    for (w, h), lw in {(1280, 720): 520, (1024, 600): 440}.items():
        img = on_background(logo, (w, h), lw, y_offset=-10)
        img.save(BOOTLOGO / f"carro_bootlogo_{w}x{h}.png", optimize=True)
        img.save(BOOTLOGO / f"carro_bootlogo_{w}x{h}.bmp")      # 24-bit BMP
        img.save(BOOTLOGO / f"carro_bootlogo_{w}x{h}.jpg", quality=95)
    # dezelfde bestanden in de app, voor 'Opstartlogo exporteren' (zonder root)
    (ASSETS / "bootlogo").mkdir(parents=True, exist_ok=True)
    for f in BOOTLOGO.iterdir():
        if f.suffix in (".png", ".jpg", ".bmp"):
            (ASSETS / "bootlogo" / f.name).write_bytes(f.read_bytes())


def main() -> None:
    logo = transparent_logo()
    (RES / "drawable-nodpi").mkdir(parents=True, exist_ok=True)
    scaled(logo, 2.0).save(RES / "drawable-nodpi" / "carro_logo.png", optimize=True)
    write_launcher_icons(logo)
    write_sounds()
    write_call_sounds()
    write_bootlogos(logo)
    p = write_bootanimation(logo)
    print(f"klaar — bootanimation {p.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
