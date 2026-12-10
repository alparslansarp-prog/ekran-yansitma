"""Alici (TV) logundan ses kesintisi ozeti.

Kullanim:
  adb -s <TV> logcat -c
  adb -s <TV> logcat -s Latency > olcum.log      (olcum bitince Ctrl+C)
  python -I tools/ses_kesinti_analizi.py olcum.log [--isinma 10] [--takilma-ms 150]

Alici her ~5 sn'de iki satir yazar (ReceiverController):
  1) "toplam n=.. | ... | ag n=.. medyan=.. p95=.. min=.. maks=.. ms | ..."
  2) "mod=.. ses ... kesinti=N ..."  (N, ses oynatici acildigindan beri toplam)
Betik art arda gelen satir ciftlerinden aralik basina kesinti artisini hesaplar, ilk --isinma
saniyeyi sayi disi birakir ve her kesintili araligin ag takilmasiyla (ag maks > --takilma-ms)
ayni aralikta olup olmadigini yazar. Ses oynatici yeniden acilirsa (sayac duserse) yeni oturum sayilir.
"""

import argparse
import re
import sys
from datetime import datetime

TIME = re.compile(r"^(\d\d-\d\d) (\d\d:\d\d:\d\d\.\d{3})")
NETWORK = re.compile(r"\| ag n=\d+ medyan=([\d.,]+) p95=([\d.,]+) min=[-\d.,]+ maks=([\d.,]+) ms")
UNDERRUNS = re.compile(r"\bkesinti=(\d+)")
MODE = re.compile(r"\bmod=(\w+)")


def number(text):
    return float(text.replace(",", "."))


def parse(lines):
    """(zaman_sn, mod, toplam_kesinti, ag_p95, ag_maks) listesi; zaman ilk satira gore."""
    rows = []
    start = None
    pending_network = None
    for line in lines:
        t = TIME.match(line)
        if not t:
            continue
        stamp = datetime.strptime("2000-" + t.group(1) + " " + t.group(2), "%Y-%m-%d %H:%M:%S.%f")
        net = NETWORK.search(line)
        if net:
            pending_network = (number(net.group(2)), number(net.group(3)))
            continue
        under = UNDERRUNS.search(line)
        if under:
            if start is None:
                start = stamp
            mode = MODE.search(line)
            p95, peak = pending_network or (None, None)
            pending_network = None
            rows.append(((stamp - start).total_seconds(), mode.group(1) if mode else "?", int(under.group(1)), p95, peak))
    return rows


def analyze(rows, warmup_s, stall_ms):
    intervals = []  # (bitis_sn, mod, artis, ag_p95, ag_maks)
    previous = None
    for row in rows:
        seconds, mode, total, p95, peak = row
        if previous is not None and seconds > warmup_s:
            # Sayac dustuyse ses oynatici yeniden acilmis: bu aralikta sayilan kadar artis
            delta = total - previous if total >= previous else total
            intervals.append((seconds, mode, delta, p95, peak))
        previous = total
    return intervals


def report(intervals, warmup_s, stall_ms, out):
    if not intervals:
        print("Isinma sonrasi aralik yok: olcum cok kisa veya log bicimi taninmadi.", file=out)
        return 1
    measured_s = intervals[-1][0] - warmup_s
    total = sum(i[2] for i in intervals)
    with_stall = sum(i[2] for i in intervals if i[4] is not None and i[4] > stall_ms)
    modes = sorted({i[1] for i in intervals})
    print(f"Mod: {', '.join(modes)}", file=out)
    print(f"Olculen sure: {measured_s:.0f} sn (ilk {warmup_s:.0f} sn haric), {len(intervals)} aralik", file=out)
    print(f"Kesinti: {total} -> dakikada {total * 60 / measured_s:.1f}" if measured_s > 0 else f"Kesinti: {total}", file=out)
    print(f"Ag takilmasi (ag maks > {stall_ms:.0f} ms) olan araliklardaki kesinti: {with_stall} / {total}", file=out)
    print("", file=out)
    print("bitis_sn | mod | kesinti | ag_p95_ms | ag_maks_ms", file=out)
    for seconds, mode, delta, p95, peak in intervals:
        if delta or (peak is not None and peak > stall_ms):
            mark = "  <- takilma" if peak is not None and peak > stall_ms else ""
            print(f"{seconds:8.0f} | {mode} | {delta:7d} | {p95 if p95 is not None else '-':>9} | {peak if peak is not None else '-':>10}{mark}", file=out)
    return 0


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("log")
    parser.add_argument("--isinma", type=float, default=10.0, help="sayi disi ilk saniyeler (varsayilan 10)")
    parser.add_argument("--takilma-ms", type=float, default=150.0, help="ag maks bu degerin ustundeyse takilma (varsayilan 150)")
    args = parser.parse_args(argv)
    with open(args.log, encoding="utf-8", errors="replace") as f:
        rows = parse(f)
    return report(analyze(rows, args.isinma, args.takilma_ms), args.isinma, args.takilma_ms, sys.stdout)


if __name__ == "__main__":
    sys.exit(main())
