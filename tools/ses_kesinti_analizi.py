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

"atilan=N" (kod cozucu girisi dolu oldugu icin atilan ses parcalari, 20 ms) da sayilir: her atma
duyulur bir bosluktur ama AudioTrack kesinti sayacina girmez (10 Aralik 2026: bir kosuda kesinti=0
gorunurken ~4.000 parca atilmisti). Ozetteki "en az duyulur bosluk" = kesinti + atma olan aralik sayisi.
"""

import argparse
import re
import sys
from datetime import datetime

TIME = re.compile(r"^(\d\d-\d\d) (\d\d:\d\d:\d\d\.\d{3})")
NETWORK = re.compile(r"\| ag n=\d+ medyan=([\d.,]+) p95=([\d.,]+) min=[-\d.,]+ maks=([\d.,]+) ms")
UNDERRUNS = re.compile(r"\bkesinti=(\d+)")
DROPPED = re.compile(r"\batilan=(\d+)")
MODE = re.compile(r"\bmod=(\w+)")


def number(text):
    return float(text.replace(",", "."))


def parse(lines):
    """(zaman_sn, mod, toplam_kesinti, ag_p95, ag_maks, toplam_atilan) listesi; zaman ilk satira gore."""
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
            dropped = DROPPED.search(line)
            rows.append(((stamp - start).total_seconds(), mode.group(1) if mode else "?", int(under.group(1)), p95, peak,
                         int(dropped.group(1)) if dropped else 0))
    return rows


def analyze(rows, warmup_s, stall_ms):
    intervals = []  # (bitis_sn, mod, kesinti_artisi, ag_p95, ag_maks, atilan_artisi)
    previous = None
    for row in rows:
        seconds, mode, total, p95, peak, dropped = row
        if previous is not None and seconds > warmup_s:
            # Sayac dustuyse ses oynatici yeniden acilmis: bu aralikta sayilan kadar artis
            prev_total, prev_dropped = previous
            delta = total - prev_total if total >= prev_total else total
            dropped_delta = dropped - prev_dropped if dropped >= prev_dropped else dropped
            intervals.append((seconds, mode, delta, p95, peak, dropped_delta))
        previous = (total, dropped)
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
    dropped = sum(i[5] for i in intervals)
    drop_intervals = sum(1 for i in intervals if i[5])
    print(f"Atilan ses parcasi: {dropped} (~{dropped * 20} ms ses), {drop_intervals} aralikta", file=out)
    gaps = total + drop_intervals
    print(f"En az duyulur bosluk (kesinti + atma olan aralik): {gaps} -> dakikada {gaps * 60 / measured_s:.1f}"
          if measured_s > 0 else f"En az duyulur bosluk: {gaps}", file=out)
    print("", file=out)
    print("bitis_sn | mod | kesinti | atilan | ag_p95_ms | ag_maks_ms", file=out)
    for seconds, mode, delta, p95, peak, dropped_delta in intervals:
        if delta or dropped_delta or (peak is not None and peak > stall_ms):
            mark = "  <- takilma" if peak is not None and peak > stall_ms else ""
            print(f"{seconds:8.0f} | {mode} | {delta:7d} | {dropped_delta:6d} | {p95 if p95 is not None else '-':>9} | {peak if peak is not None else '-':>10}{mark}", file=out)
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
