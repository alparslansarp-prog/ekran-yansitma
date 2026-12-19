"""Feyluno simge ve banner uretici (yalniz Python standart kutuphanesi + Windows'taki Edge).

Calistirma: python docs/marka/uret.py   (ciktilar docs/marka/ altina yazilir)
Koordinatlar kaynak gorselin (1254x1254) piksel koordinatlaridir.
"""

import pathlib
import subprocess
import sys
import tempfile
import time

KLASOR = pathlib.Path(__file__).resolve().parent
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"

TURKUAZ = "#29F8DE"
LACIVERT = "#020459"

# Sekil: arka ekran, on ekran (F ve nokta delik olarak), iki sinyal yayi.
ARKA_EKRAN = (
    "M433,370 L1094,208 L1094,727 L900,778 L901,711 L1030,676 L1031,287 "
    "L497,419 L497,516 L433,532 Z"
)
ON_EKRAN = (
    "M159,626 L846,465 Q874,459 874,492 L874,892 L159,1033 Z "
    # F
    "M489,610 L795,551 L746,637 L513,684 L513,736 L718,696 L669,782 L513,812 "
    "L512,881 L397,956 L395,723 C395,668 432,622 489,610 Z "
    # nokta
    "M833,488 a16.5,16 0 1,0 33,0 a16.5,16 0 1,0 -33,0 Z"
)
YAYLAR = (
    "M841,347 C933,342 1004,406 1009,492 L975,494 C972,427 916,374 841,379 Z "
    "M841,407 C896,403 941,443 943,496 L911,498 C908,462 879,435 841,438 Z"
)
SEKIL = " ".join([ARKA_EKRAN, ON_EKRAN, YAYLAR])

# Seklin sinir kutusu: x 159..1094, y 208..1033
MERKEZ_X, MERKEZ_Y = 626.5, 620.5
YARICAP = 623.5  # merkezden en uzak kose
# Uyarlanabilir simge: 108 dp tuval, her maskede gorunen guvenli daire 66 dp capinda.
OLCEK = 33 / YARICAP

# "Feyluno" yazisi: kalin cizgilerle, buyuk harf yuksekligi 100 birim.
YAZI = (
    "M7,100 V0 M7,7 H52 M7,52 H44 "  # F
    "M69,64 H127 A29,29 0 1 0 118.5,84.5 "  # e
    "M145,28 L173,95 M199,28 L159,129 "  # y
    "M219,0 V100 "  # l
    "M243,28 V68 A25,25 0 0 0 293,68 M293,28 V100 "  # u
    "M319,100 V28 M319,60 A25,25 0 0 1 369,60 V100 "  # n
    "M389,64 A29,29 0 1 0 447,64 A29,29 0 1 0 389,64 Z"  # o
)
YAZI_KALINLIK = 14
YAZI_GENISLIK = 454


def svg(genislik, yukseklik, govde, kutu=None):
    kutu = kutu or f"0 0 {genislik} {yukseklik}"
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{genislik}" height="{yukseklik}" '
        f'viewBox="{kutu}">{govde}</svg>\n'
    )


def sekil(renk):
    return f'<path fill="{renk}" fill-rule="evenodd" d="{SEKIL}"/>'


def yerlestir(govde, x, y, olcek):
    """Seklin merkezini (x, y) noktasina koyar."""
    return (
        f'<g transform="translate({x},{y}) scale({olcek}) '
        f'translate({-MERKEZ_X},{-MERKEZ_Y})">{govde}</g>'
    )


def simge_108(zemin=TURKUAZ, renk=LACIVERT):
    arka = f'<rect width="108" height="108" fill="{zemin}"/>' if zemin else ""
    return arka + yerlestir(sekil(renk), 54, 54, OLCEK)


def banner_govde():
    sekil_olcek = 112 / 935
    yazi_olcek = 160 / YAZI_GENISLIK
    return (
        f'<rect width="320" height="180" fill="{TURKUAZ}"/>'
        + yerlestir(sekil(LACIVERT), 75, 90, sekil_olcek)
        + f'<g transform="translate(142,72.4) scale({yazi_olcek})">'
        + f'<path fill="none" stroke="{LACIVERT}" stroke-width="{YAZI_KALINLIK}" d="{YAZI}"/></g>'
    )


def vector(genislik, yukseklik, govde):
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{genislik}dp"\n    android:height="{yukseklik}dp"\n'
        f'    android:viewportWidth="{genislik}"\n    android:viewportHeight="{yukseklik}">\n'
        f"{govde}</vector>\n"
    )


def vector_sekil(x, y, olcek, renk):
    return (
        f'    <group android:translateX="{x - MERKEZ_X * olcek:.3f}" '
        f'android:translateY="{y - MERKEZ_Y * olcek:.3f}"\n'
        f'        android:scaleX="{olcek:.6f}" android:scaleY="{olcek:.6f}">\n'
        f'        <path android:fillColor="{renk}" android:fillType="evenOdd"\n'
        f'            android:pathData="{SEKIL}" />\n'
        "    </group>\n"
    )


def vector_dikdortgen(genislik, yukseklik, renk):
    return (
        f'    <path android:fillColor="{renk}" '
        f'android:pathData="M0,0h{genislik}v{yukseklik}h-{genislik}z" />\n'
    )


def android_dosyalari():
    hedef = KLASOR / "android"
    hedef.mkdir(exist_ok=True)
    on_plan = vector(108, 108, vector_sekil(54, 54, OLCEK, LACIVERT))
    tek_renk = vector(108, 108, vector_sekil(54, 54, OLCEK, "#FFFFFF"))
    arka = vector(108, 108, vector_dikdortgen(108, 108, TURKUAZ))
    yazi_olcek = 160 / YAZI_GENISLIK
    banner = vector(
        320,
        180,
        vector_dikdortgen(320, 180, TURKUAZ)
        + vector_sekil(75, 90, 112 / 935, LACIVERT)
        + f'    <group android:translateX="142" android:translateY="72.4"\n'
        + f'        android:scaleX="{yazi_olcek:.6f}" android:scaleY="{yazi_olcek:.6f}">\n'
        + f'        <path android:strokeColor="{LACIVERT}" android:strokeWidth="{YAZI_KALINLIK}"\n'
        + f'            android:pathData="{YAZI}" />\n'
        + "    </group>\n",
    )
    uyarlanabilir = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@drawable/ic_launcher_background" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
        '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
        "</adaptive-icon>\n"
    )
    for ad, icerik in {
        "ic_launcher_background.xml": arka,
        "ic_launcher_foreground.xml": on_plan,
        "ic_launcher_monochrome.xml": tek_renk,
        "tv_banner.xml": banner,
        "ic_launcher.xml": uyarlanabilir,
    }.items():
        (hedef / ad).write_text(icerik, encoding="utf-8", newline="\n")


def png(svg_metni, genislik, yukseklik, hedef):
    """Edge ile SVG'yi tam olculu PNG'ye cevirir."""
    hedef = pathlib.Path(hedef)
    hedef.unlink(missing_ok=True)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as gecici:
        sayfa = pathlib.Path(gecici) / "s.html"
        sayfa.write_text(
            '<!DOCTYPE html><meta charset="utf-8"><style>html,body{margin:0;padding:0;'
            "overflow:hidden}svg{display:block}</style>" + svg_metni,
            encoding="utf-8",
        )
        subprocess.run(
            [EDGE, "--headless=new", "--disable-gpu", "--hide-scrollbars",
             "--force-device-scale-factor=1", f"--user-data-dir={gecici}/profil",
             f"--window-size={genislik},{yukseklik}", f"--screenshot={hedef}",
             sayfa.as_uri()],
            check=True, capture_output=True, timeout=60,
        )
        # Edge baslatici sureci dosya yazilmadan donebiliyor.
        for _ in range(100):
            time.sleep(0.3)
            if hedef.exists() and hedef.stat().st_size > 0:
                break
        else:
            raise RuntimeError(f"Edge ciktiyi yazmadi: {hedef}")
        time.sleep(1)


def onizleme():
    """Telefon ana ekrani boyutunda ve TV banner'i ile tek gorsel."""
    def maskeli(x, y, boy, rx, kimlik, zemin=TURKUAZ, renk=LACIVERT):
        # Cihazda gorunen alan 108 dp'nin ortadaki 72 dp'sidir.
        return (
            f'<clipPath id="{kimlik}"><rect x="{x}" y="{y}" width="{boy}" height="{boy}" rx="{rx}"/></clipPath>'
            f'<g clip-path="url(#{kimlik})"><svg x="{x}" y="{y}" width="{boy}" height="{boy}" '
            f'viewBox="18 18 72 72">{simge_108(zemin, renk)}</svg></g>'
        )

    def etiket(x, y, metin, renk="#fff", boy=20):
        return (
            f'<text x="{x}" y="{y}" fill="{renk}" font-family="Segoe UI" font-size="{boy}" '
            f'text-anchor="middle">{metin}</text>'
        )

    govde = '<rect width="1000" height="560" fill="#263445"/>'
    govde += etiket(500, 36, "Telefon ana ekrani boyutunda (yaklasik 48 dp = 144 px)")
    for i, (rx, ad) in enumerate([(72, "Daire"), (44, "Yuvarlak kare"), (16, "Kare")]):
        x = 110 + i * 210
        govde += maskeli(x, 60, 144, rx, f"m{i}") + etiket(x + 72, 232, "Feyluno") + etiket(x + 72, 258, ad, "#9fb0c3", 16)
    govde += maskeli(740, 60, 144, 72, "tek", "#D7E3FF", "#1B3A6B")
    govde += etiket(812, 232, "Feyluno") + etiket(812, 258, "Temali (tek renk)", "#9fb0c3", 16)
    govde += maskeli(110, 290, 72, 36, "k1") + maskeli(196, 290, 48, 24, "k2")
    govde += etiket(178, 390, "kucuk boyutlar", "#9fb0c3", 16)
    govde += etiket(640, 300, "TV banner'i (320 x 180)")
    govde += f'<svg x="480" y="320" width="320" height="180" viewBox="0 0 320 180">{banner_govde()}</svg>'
    return svg(1000, 560, govde)


def main():
    (KLASOR / "feyluno-sekil.svg").write_text(
        svg(935, 825, sekil(LACIVERT), "159 208 935 825"), encoding="utf-8", newline="\n")
    (KLASOR / "feyluno-simge.svg").write_text(
        svg(108, 108, simge_108()), encoding="utf-8", newline="\n")
    (KLASOR / "feyluno-tv-banner.svg").write_text(
        svg(320, 180, banner_govde()), encoding="utf-8", newline="\n")
    android_dosyalari()
    # Play simgesi: tam kare, kose yok (Play kendisi keser).
    png(svg(512, 512, simge_108(), "18 18 72 72"), 512, 512, KLASOR / "play-simge-512.png")
    png(svg(320, 180, banner_govde()), 320, 180, KLASOR / "tv-banner-320x180.png")
    png(onizleme(), 1000, 560, KLASOR / "onizleme.png")


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--karsilastir":
        # Kaynakla ayni koordinatlarda beyaz zemin uzerine siyah sekil (dogruluk kontrolu).
        png(svg(1254, 1254, '<rect width="1254" height="1254" fill="#fff"/>' + sekil("#000")),
            1254, 1254, pathlib.Path(sys.argv[2]).resolve())
    else:
        main()
