#!/usr/bin/env python3
"""
make_icons.py — Gera todos os PNGs de ícone do YamuziSU Manager.

Renderiza os SVGs vetoriais de .github/assets para os mipmap-* do Android:
  - ic_launcher.png            (ícone completo com fundo, legacy/launcher)
  - ic_launcher_foreground.png (camada foreground do adaptive icon)
  - ic_launcher_monochrome.png (camada monochrome / themed icon)

Requer: cairosvg (instale com `pip install cairosvg`).

Uso:
  python3 scripts/make_icons.py
"""

from __future__ import annotations

import pathlib
import sys

try:
    import cairosvg
except ImportError:
    sys.exit("[make_icons] cairosvg não encontrado. Instale com: pip install cairosvg")

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / ".github" / "assets"
RES = ROOT / "manager" / "app" / "src" / "main" / "res"

# Densidades Android -> tamanho do ícone legacy (ic_launcher)
LEGACY_SIZES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}

# Densidades Android -> tamanho da camada adaptive (base 108dp)
ADAPTIVE_SIZES = {
    "mdpi": 108,
    "hdpi": 162,
    "xhdpi": 216,
    "xxhdpi": 324,
    "xxxhdpi": 432,
}


def render(svg: pathlib.Path, png: pathlib.Path, size: int) -> None:
    cairosvg.svg2png(
        url=str(svg),
        write_to=str(png),
        output_width=size,
        output_height=size,
        background_color=None,  # mantém transparência nas camadas
    )
    print(f"  [+] {png.relative_to(ROOT)} ({size}x{size})")


def main() -> None:
    full = ASSETS / "yamuzisu-icon.svg"
    foreground = ASSETS / "yamuzisu-icon-foreground.svg"
    monochrome = ASSETS / "yamuzisu-icon-monochrome.svg"

    for svg in (full, foreground, monochrome):
        if not svg.is_file():
            sys.exit(f"[make_icons] SVG ausente: {svg}")

    print("[make_icons] Gerando ícones do YamuziSU Manager...")

    for density, size in LEGACY_SIZES.items():
        out_dir = RES / f"mipmap-{density}"
        out_dir.mkdir(parents=True, exist_ok=True)
        # Ícone legacy: squircle com cantos transparentes (o gradiente já traz o fundo)
        render(full, out_dir / "ic_launcher.png", size)
        print(f"  [+] mipmap-{density}/ic_launcher.png ({size}x{size})")

    for density, size in ADAPTIVE_SIZES.items():
        out_dir = RES / f"mipmap-{density}"
        out_dir.mkdir(parents=True, exist_ok=True)
        render(foreground, out_dir / "ic_launcher_foreground.png", size)
        render(monochrome, out_dir / "ic_launcher_monochrome.png", size)

    print("[make_icons] Concluído.")


if __name__ == "__main__":
    main()
