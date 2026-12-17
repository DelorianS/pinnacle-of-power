"""Summarize one or more ValeCheck timing CSVs with the Python standard library."""

import argparse
import csv
from pathlib import Path
from statistics import mean


def percentile(ordered, fraction):
    index = fraction * (len(ordered) - 1)
    low = int(index)
    high = min(low + 1, len(ordered) - 1)
    return ordered[low] + (ordered[high] - ordered[low]) * (index - low)


def summarize(path):
    with path.open(newline="") as source:
        frames = [(int(step), int(ns) / 1e6) for step, ns, _ in csv.reader(source)]
    if not frames or frames[0][0] > 170 or frames[-1][0] < 1590:
        raise ValueError(f"{path} does not contain two complete laps")
    for name, start, end in [("first", 160, 880), ("repeat", 880, 1600)]:
        # The probe grabs a screenshot at step 255. Ignore the capture window.
        times = sorted(ms for step, ms in frames if start <= step < end and not 240 <= step <= 270)
        if not times or times[0] <= 0:
            raise ValueError(f"Invalid frame intervals in {path} ({name})")
        print(f"{path.stem:12} {name:6} {len(times):5} {1000 / mean(times):6.2f} "
              f"{percentile(times, .95):7.2f} {percentile(times, .99):7.2f} "
              f"{times[-1]:7.2f} {sum(ms > 20 for ms in times):5} "
              f"{sum(ms > 1000 / 30 for ms in times):6}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csvs", type=Path, nargs="+")
    args = parser.parse_args()
    print("Run          Lap    Frames   FPS  p95 ms  p99 ms  max ms   >20 >33.33")
    for path in args.csvs:
        summarize(path)
