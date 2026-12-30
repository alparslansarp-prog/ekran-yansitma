"""Marka PNG'leri uretici (yalniz Python standart kutuphanesi + Windows'taki Edge).

Calistirma: python docs/marka/uret.py   (ciktilar bu klasore yazilir)

Kaynaklar proje sahibinin onayladigi logo dosyalaridir (30 Aralik 2026) ve elle DEGISTIRILMEZ:
- feyluno-simge.svg, feyluno-isaret-acik-zemin.svg, feyluno-isaret-koyu-zemin.svg
- android/*.xml : uygulamalardaki vektor dosyalarinin kopyasi (uyarlanir simge, isaret, TV banner)

Uretilenler:
- play-simge-512.png   : Play magaza simgesi (feyluno-simge.svg)
- tv-banner-320x180.png: TV banner'i (android/tv_banner.xml)
"""

import pathlib
import re
import subprocess
import tempfile

KLASOR = pathlib.Path(__file__).resolve().parent
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"


def vektor_govdesi(xml_yolu):
    """Android vektor dosyasindaki yollari SVG yollarina cevirir."""
    govde = ""
    for yol in re.finditer(r"<path(.*?)/>", pathlib.Path(xml_yolu).read_text(encoding="utf-8"), re.S):
        oz = dict(re.findall(r'android:(\w+)="([^"]*)"', yol.group(1)))
        govde += (
            f'<path fill="#{oz.get("fillColor", "#000000")[-6:]}" fill-opacity="{oz.get("fillAlpha", "1")}" '
            f'fill-rule="evenodd" d="{oz["pathData"]}"/>'
        )
    return govde


def png(svg, genislik, yukseklik, hedef):
    html = f'<html><body style="margin:0;overflow:hidden">{svg}</body></html>'
    with tempfile.TemporaryDirectory() as gecici:
        dosya = pathlib.Path(gecici) / "s.html"
        dosya.write_text(html, encoding="utf-8")
        subprocess.run(
            [EDGE, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
             f"--user-data-dir={gecici}/p", f"--window-size={genislik},{yukseklik}", f"--screenshot={hedef}",
             dosya.as_uri()],
            check=True, capture_output=True, timeout=120,
        )
    print(pathlib.Path(hedef).name, pathlib.Path(hedef).stat().st_size)


def banner_svg(genislik):
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{genislik}" height="{genislik * 180 // 320}" '
        f'viewBox="0 0 320 180">{vektor_govdesi(KLASOR / "android" / "tv_banner.xml")}</svg>'
    )


def main():
    png((KLASOR / "feyluno-simge.svg").read_text(encoding="utf-8"), 512, 512, KLASOR / "play-simge-512.png")
    png(banner_svg(320), 320, 180, KLASOR / "tv-banner-320x180.png")


if __name__ == "__main__":
    main()
