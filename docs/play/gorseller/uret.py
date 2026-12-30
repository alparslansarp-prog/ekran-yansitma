"""Magaza gorselleri uretici (yalniz Python standart kutuphanesi + Windows'taki Edge).

Calistirma: python docs/play/gorseller/uret.py   (ciktilar bu klasore yazilir)

- one-cikan-gorsel-telefon.png / -tv.png : 1024x500
- tv-banner-1280x720.png
- telefon-1..4.png : 1080x1920; gercek cihaz goruntusu (docs/ekranlar/yeni/) + ust yazi.
- telefon-0-yan-yana-taslak.png : TV + telefon ayni icerikle (ilk gorsel adayi)
  Cihaz goruntusu 1080x2340 (oran 2,17); Play en fazla 2:1 kabul ettigi icin goruntu kucultulup
  cerceveye yerlestirilir, icerigi degistirilmez.
"""

import pathlib
import subprocess
import tempfile

KLASOR = pathlib.Path(__file__).resolve().parent
DEPO = KLASOR.parents[2]
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
EKRANLAR = DEPO / "docs" / "ekranlar" / "yeni"
FONTLAR = DEPO / "android-sender" / "app" / "src" / "main" / "res" / "font"

TURKUAZ = "#29F8DE"
LACIVERT = "#020459"

MARKA = DEPO / "docs" / "marka"


def logo(boy, zemin="acik"):
    """Feyluno isareti (docs/marka; acik ya da koyu zemin icin), kenar boslugu kirpilmis."""
    svg = (MARKA / f"feyluno-isaret-{zemin}-zemin.svg").read_text(encoding="utf-8")
    yollar = svg[svg.index("<path"):svg.rindex("</svg>")]
    return f'<svg width="{boy}" height="{boy * 376 // 350}" viewBox="84 68 350 376">{yollar}</svg>'


def banner_svg(genislik):
    """Uygulamadaki TV banner'i (docs/marka/android/tv_banner.xml), buyutulmus."""
    import re
    govde = ""
    for yol in re.finditer(r"<path(.*?)/>", (MARKA / "android" / "tv_banner.xml").read_text(encoding="utf-8"), re.S):
        oz = dict(re.findall(r'android:(\w+)="([^"]*)"', yol.group(1)))
        govde += f'<path fill="#{oz["fillColor"][-6:]}" fill-rule="evenodd" d="{oz["pathData"]}"/>'
    return f'<svg width="{genislik}" height="{genislik * 180 // 320}" viewBox="0 0 320 180">{govde}</svg>'


def sayfa(genislik, yukseklik, govde, stil=""):
    return f"""<!DOCTYPE html><html><head><meta charset="utf-8"><style>
@font-face {{ font-family: Grotesk; src: url('{(FONTLAR / "space_grotesk.ttf").as_uri()}'); font-weight: 300 700; }}
@font-face {{ font-family: Inter; src: url('{(FONTLAR / "inter.ttf").as_uri()}'); font-weight: 100 900; }}
* {{ margin: 0; padding: 0; box-sizing: border-box; }}
html, body {{ width: {genislik}px; height: {yukseklik}px; overflow: hidden; font-family: Inter; }}
h1 {{ font-family: Grotesk; font-weight: 700; }}
{stil}
</style></head><body>{govde}</body></html>"""


def png(html, genislik, yukseklik, ad):
    hedef = KLASOR / ad
    with tempfile.TemporaryDirectory() as gecici:
        dosya = pathlib.Path(gecici) / "s.html"
        dosya.write_text(html, encoding="utf-8")
        subprocess.run(
            [EDGE, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
             f"--user-data-dir={gecici}/p", f"--window-size={genislik},{yukseklik}", f"--screenshot={hedef}",
             "--virtual-time-budget=3000", dosya.as_uri()],
            check=True, capture_output=True, timeout=120,
        )
    print(ad, hedef.stat().st_size)


def one_cikan(ad, baslik, alt):
    govde = f"""
<div style="display:flex;width:1024px;height:500px">
  <div style="width:400px;background:{TURKUAZ};display:flex;align-items:center;justify-content:center">{logo(250)}</div>
  <div style="flex:1;background:{LACIVERT};display:flex;flex-direction:column;justify-content:center;padding:0 56px">
    <h1 style="color:#fff;font-size:76px;line-height:1">{baslik}</h1>
    <p style="color:{TURKUAZ};font-size:31px;font-weight:600;margin-top:26px;line-height:1.3">{alt}</p>
  </div>
</div>"""
    png(sayfa(1024, 500, govde), 1024, 500, ad)


def tv_banner():
    # Play'deki TV banner'i uygulamadaki banner ile ayni olmali
    png(sayfa(1280, 720, banner_svg(1280)), 1280, 720, "tv-banner-1280x720.png")


def telefon(no, kaynak, baslik):
    # Cihaz goruntusu 1080x2340 -> 660x1430 (oran korunur), yuvarlak koseli cerceve icinde
    govde = f"""
<div style="width:1080px;height:1920px;background:{LACIVERT};display:flex;flex-direction:column;align-items:center">
  <h1 style="color:#fff;font-size:68px;line-height:1.15;text-align:center;margin-top:110px;height:240px;padding:0 70px">{baslik}</h1>
  <img src="{(EKRANLAR / kaynak).as_uri()}" style="width:660px;height:1430px;border-radius:44px;border:8px solid {TURKUAZ};margin-top:40px">
</div>"""
    png(sayfa(1080, 1920, govde), 1080, 1920, f"telefon-{no}.png")


def tv_cerceve(kaynak, genislik):
    """16:9 TV goruntusu, ince cerceve ve ayakla."""
    yukseklik = genislik * 9 // 16
    return f"""
<div style="display:flex;flex-direction:column;align-items:center">
  <img src="{kaynak.as_uri()}" style="width:{genislik}px;height:{yukseklik}px;border:10px solid #0B0E2E;border-radius:14px;background:#000;box-shadow:0 24px 60px rgba(0,0,0,.45)">
  <div style="width:{genislik // 3}px;height:14px;background:#0B0E2E;border-radius:0 0 10px 10px"></div>
</div>"""


def yan_yana(ad, tv_kaynak, telefon_kaynak, baslik):
    # Ilk gorsel: TV ve telefon ayni icerigi gosterirken; ikisi de gercek cihaz goruntusu
    govde = f"""
<div style="width:1080px;height:1920px;background:{LACIVERT};display:flex;flex-direction:column;align-items:center;position:relative">
  <h1 style="color:#fff;font-size:76px;line-height:1.12;text-align:center;margin-top:120px;padding:0 60px">{baslik}</h1>
  <div style="margin-top:110px">{tv_cerceve(tv_kaynak, 980)}</div>
  <img src="{telefon_kaynak.as_uri()}" style="position:absolute;left:345px;top:900px;width:390px;height:845px;border-radius:34px;border:8px solid {TURKUAZ};box-shadow:0 24px 60px rgba(0,0,0,.55)">
</div>"""
    png(sayfa(1080, 1920, govde), 1080, 1920, ad)


def tv_kart(ad, tv_kaynak, baslik, alt):
    # TV ve alt yazi, basligin altinda kalan alanin ortasinda (alt yari bos kalmasin)
    govde = f"""
<div style="width:1080px;height:1920px;background:{LACIVERT};display:flex;flex-direction:column;align-items:center">
  <h1 style="color:#fff;font-size:68px;line-height:1.15;text-align:center;margin-top:110px;height:240px;padding:0 70px">{baslik}</h1>
  <div style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;padding-bottom:110px">
    {tv_cerceve(tv_kaynak, 1030)}
    <p style="color:{TURKUAZ};font-size:44px;font-weight:600;text-align:center;margin-top:80px;padding:0 90px;line-height:1.35">{alt}</p>
  </div>
</div>"""
    png(sayfa(1080, 1920, govde), 1080, 1920, ad)


def main():
    one_cikan("one-cikan-gorsel-telefon.png", "Feyluno", "Telefonunuzu TV'ye yansıtın")
    one_cikan("one-cikan-gorsel-tv.png", "Feyluno TV", "Telefon ekranını bu TV'de görün")
    tv_banner()
    telefon(1, "tel-37-ana-ekran-film-oturma-odasi-temiz.png", "Tek dokunuşla TV'ye yansıtın")
    telefon(2, "tel-06-yansitma-film.png", "Film ya da oyun: modu siz seçin")
    telefon(3, "tel-01-ilk-acilis.png", "QR ya da PIN ile eşleşin")
    # telefon-4: klavyeli PIN ekrani yerine TV'deki PIN ekrani (goruntudeki PIN gecersiz)
    tv_kart("telefon-4.png", EKRANLAR / "tv-04-pin.png", "Yalnızca eşleşen cihaz bağlanır",
            "PIN yalnızca TV ekranında görünür")
    # TASLAK (onay bekliyor): ilk gorsel adayi; son surumle ve yatay icerikle yeniden cekilecek
    yan_yana("telefon-0-yan-yana-taslak.png", KLASOR / "tv-1-yansitma.png", EKRANLAR / "tel-06-yansitma-film.png",
             "Telefonunuzdaki her şey, TV'de")


if __name__ == "__main__":
    main()
