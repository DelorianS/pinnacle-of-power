# Vale on Tatooine

This is a local benchmark of the installed Swass mod version, Pinnacle of Power 0.37.1 (49be277), on Forge 1.20.1 with Java 17.0.4. The test PC has a Ryzen 7 5800X, RTX 3060 Ti, 16 GiB RAM and a 60 Hz display.

## Settings

- Fullscreen 1920 × 1080, Fancy, render and simulation distances both 6, entity distance 100%, all particles, mipmaps 4.
- Oculus with Vale r5.10.1, shadow distance 64 blocks, shadow quality 1, generated normals and coated textures enabled. Block reflections, water reflections and light shafts all at 1.
- Embeddium with three chunk workers and two frames of CPU render ahead. Distant Horizons at 96 chunks, medium horizontal and vertical quality, two workers at 50% duty.
- The baseline uses a 60 FPS limit, VSync off, G1 and a 12 GiB maximum heap.

## How the measurements were taken

Each run started a fresh client in an isolated directory with a fresh copy of the same existing world and its distant terrain cache. A test-only Forge event subscriber teleported a creative player to swplanets:tatooine at noon. After about 7.5 seconds it flew two 36-second laps, turning to face the direction of travel. At tick t within a lap, a = 2πt / 720. The target position in blocks was

    x = -2040 + 46 sin(2a)
    y =   119 +  6 sin(a)
    z =   914 + 110 cos(a)

This covers the Mos Eisley area and nearby desert. It does not measure combat, fresh world generation or a long session. Entity counts, Java compilation and OS load can vary between launches.

The CSV columns are client tick, interval between consecutive Forge render starts in nanoseconds and render duration in nanoseconds. Only the interval is used. These are game frame times, not measurements of when a frame appeared on the panel. The first lap excludes ticks 240 through 270 around a screenshot at tick 255. The second includes every recorded interval. FPS is frames divided by elapsed time. The 99th percentile is the time within which 99% of frames completed. A frame over 33.33 ms takes more than two 60 Hz refresh periods.

Run `python tools/perf/vale_report.py build/vale-perf/build/swassCheck/base.csv` with additional CSV paths to compare runs. The copied game, save, logs and instrumented JAR stay outside source control.

## Results

| Run | VSync | FPS limiter | Java collector | Maximum heap |
| --- | --- | ---: | --- | ---: |
| base | Off | 60 | G1 | 12 GiB |
| zgc | Off | 60 | ZGC | 12 GiB |
| sync | On | 120 | G1 | 12 GiB |
| smooth | On | 120 | ZGC | 6 GiB |
| verify | On | 120 | ZGC | 6 GiB |
| confirm | On | 120 | G1 | 12 GiB |

```text
Run          Lap    Frames   FPS  p95 ms  p99 ms  max ms   >20 >33.33
base         first   1610  46.79   31.10   43.89   88.53   788     63
base         repeat  2087  57.97   19.86   26.29   47.08    97      9
zgc          first   1694  49.08   31.62   48.98  591.09   494     75
zgc          repeat  2104  58.44   18.88   21.12  143.51    35      3
sync         first   2048  59.49   19.74   23.36   56.28    88     10
sync         repeat  2160  60.00   18.53   19.04   43.01     8      7
smooth       first   2056  59.72   19.44   22.18   48.38    75      1
smooth       repeat  2160  60.00   18.48   19.01   23.93     6      0
verify       first   2043  59.34   19.81   23.68   40.03    92      4
verify       repeat  2160  60.00   18.50   18.95   24.43     5      0
confirm      first   2050  59.55   19.38   24.39   49.07    74     13
confirm      repeat  2160  60.00   18.40   18.96   35.55    13      3
```

On this 60 Hz display, enable VSync and set Max Framerate to 120 so the display sets the pace. This is the **sync** row, retested in **confirm**. The first VSync trial reduced frames longer than 20 ms from 885 to 96 across both laps while keeping Vale and Distant Horizons quality intact. A higher refresh display or a driver override can change the effective cap. To revert, turn VSync off and set Max Framerate to 60.

The **smooth** and **verify** trials also set a 6144 MiB maximum heap and added `-XX:+UseZGC` for Java 17. These are experimental profile-specific settings. The two changes were tested together. The trials do not establish that either change alone caused the difference, or that a 6 GiB heap is enough for every planet and play session.
