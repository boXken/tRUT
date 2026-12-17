# tRUT — Realme GT6T Timer Root Front-End

A small Android front-end that drives the **CVE-2026-98260** POSIX CPU-timer
local privilege-escalation PoC on the **Realme GT6T**.

The exploit itself lives in the backend repository
([`timerROOT_GT6T/timer`](https://github.com/boXken/timerROOT_GT6T/tree/main/timer));
this app is only the controller. It deploys the prebuilt exploit binary for your
kernel, runs it through **Shizuku** (shell UID), and streams the output to an
on-screen console.

> **Note:** the C source and binary under `app/src/main/assets/` are **not
> tracked** by this repository (see `.gitignore`). They mirror
> [`boXken/timerROOT_GT6T`](https://github.com/boXken/timerROOT_GT6T):
>
> | Asset | Mirror of | Notes |
> |---|---|---|
> | `app/src/main/assets/gt6t_timer.c` | [`timer/gt6t_timer.c`](https://github.com/boXken/timerROOT_GT6T/blob/a6fb3cf385323e477765006ee3640a6a6957a4f0/timer/gt6t_timer.c) | Byte-identical copy (commit `a6fb3cf`, SHA-256 `9F8B36FC114C617806BECB4FB9881408232F49600D94E095BBD887A6F8B16358`) |
> | `app/src/main/assets/gt6t_timer` | Built from `timer/gt6t_timer.c` | AArch64 PIE built with the NDK command below (SHA-256 `D3FB9FBA066A75AA8FADADE9A041CC1A974158D4EF57E36F237CFA6D64197248`) |
>
> Rebuild the asset from the backend source:
>
> ```bash
> $NDK/toolchains/llvm/prebuilt/<host>/bin/clang \
>   --target=aarch64-linux-android21 \
>   -O2 -Wall -Wno-unused-result -pthread \
>   gt6t_timer.c -o app/src/main/assets/gt6t_timer
> cp gt6t_timer.c app/src/main/assets/gt6t_timer.c
> ```
>
> The source repo is `https://github.com/boXken/timerROOT_GT6T`
> (`timer/gt6t_timer.c`, commit `a6fb3cf`); the binary is built from that
> source.

> ⚠️ **Research use only.** This is not a one-tap consumer root tool and not a
> permanent root solution. Use it only on hardware you own or are explicitly
> authorized to test. A failed run can panic and reboot the device.

---

## Features

- **Kernel-aware binary selection** — reads `uname -r` through Shizuku and
  deploys the matching exploit build automatically.
- **One-tap Prepare / Start** — pushes the binary to `/data/local/tmp` and
  launches the fake-cred + KernelSU late-load chain.
- **Live log console** — streams stdout/stderr, with a *Fetch Log File* button
  for the detached (`nohup`) run.
- **Debug tools** — run `target`, `probe`, or `fake` individually.
- **Detached mode** — runs the exploit in the background so the shell returns.
- **Material 3 UI** with light/dark themes.

---

## Requirements

| Requirement | Notes |
|---|---|
| Realme GT6T | Kernel `6.1.141` (build .1200) or `6.1.157` (build .1310 / .1320 / COS17 17.0.1.200) |
| Android 10+ | `minSdk 29` |
| [Shizuku](https://shizuku.rikka.app/) | Installed, server started, permission granted to tRUT |
| KernelSU (or a fork) | Installed so the late-load chain can hand off root |

---

## Download

The signed release APK is committed to this repository:

**[⬇ tRUT-v1.3.apk](https://github.com/boXken/tRUT/raw/master/release/tRUT-v1.3.apk)**

**v1.3** adds **ColorOS 17** (`17.0.1.200`, kernel
`6.1.157-android14-11-o-gfa18a61ca1b1`) support and switches to the
quad-profile `gt6t_timer` binary (`gt6t-1200`, `gt6t-1310`, `gt6t-1320`,
`gt6t-cos17`).

Or build it yourself (see [Building](#building)).

---

## Usage

1. Install **KernelSU** (or a fork).
2. Install **Shizuku**, start its server, and grant **tRUT** permission.
3. Open **tRUT** — the Shizuku status indicator should turn green.
4. Tap **Prepare** and wait a second. This is only needed on first use; after
   that you can go straight to **Start**.
5. Tap **Start** and watch the log console:
   - If it reports **“base calibration failed”**, reboot the device and retry.
     Do **not** immediately retry `fake` — it can panic the kernel.
   - If KernelSU opens, grant the elevation request.

### Debug buttons

| Button | Runs | Purpose |
|---|---|---|
| **Target** | `gt6t_timer target` | Detect kernel, print profile and timer site. No writes. |
| **Probe** | `gt6t_timer probe` | Run the page-type probe only. |
| **Fake** | `gt6t_timer fake` | Full fake-cred + KernelSU late-load chain. |

Enable **Detached mode** to run `fake` via `nohup` and use **Fetch Log File**
to read `/data/local/tmp/gt6t_fake.log`.

---

## Supported kernels

| Profile | Kernel release | Page size |
|---|---|---|
| `gt6t-1200` | `6.1.141-android14-11-o-gf61012bbfa24` | 4K |
| `gt6t-1310` | `6.1.157-android14-11-o-g00d81d97d759` | 4K |
| `gt6t-1320` | `6.1.157-android14-11-o-g81a959b30460` | 4K |
| `gt6t-cos17` | `6.1.157-android14-11-o-gfa18a61ca1b1` (ColorOS 17 / 17.0.1.200) | 4K |

If the kernel release matches none of these profiles, the quad-profile
`gt6t_timer` binary prints a clear *unsupported kernel* message and exits
without touching the kernel.

---

## How it works

1. `BinaryDeployer` reads `uname -r` through the Shizuku `UserService`.
2. It deploys the single quad-profile asset (`gt6t_timer`) to
   `/data/local/tmp/gt6t_timer` with `chmod 755`; the binary selects the
   matching profile for .1200, .1310, .1320 or COS17 itself.
3. `ShellExecutionManager` runs the binary as the **shell** user (`uid 2000`)
   and streams the output back to the UI.

The exploit chain itself (trigger → leak → reclaim → write → endgame) is
documented in the backend repository.

---

## Project structure

```
.
├── app/
│   └── src/main/
│       ├── assets/          # gitignored; fetched from timerROOT_GT6T/timer
│       │   ├── gt6t_timer    # quad-profile binary (.1200/.1310/.1320/COS17)
│       │   └── gt6t_timer.c  # local copy of timer/gt6t_timer.c
│       ├── java/com/fsp/trut/
│       │   ├── MainActivity.kt
│       │   ├── shizuku/     # Shizuku manager, user service, deployer, executor
│       │   └── ui/          # ViewModel + Compose theme
│       └── aidl/            # IUserService
├── gradle/                  # wrapper + version catalog
├── release/
│   └── tRUT-v1.3.apk        # signed release artifact
└── README.md
```

---

## Building

Requirements: JDK 17+, Android SDK 35, Android Studio (or the Gradle CLI).

```bash
# Debug build
./gradlew assembleDebug

# Release build (signed with the debug key — see note below)
./gradlew assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.

> **Note:** the `release` build type currently uses the debug signing config so
> the APK installs without extra setup. Replace it with your own keystore
> before distributing builds publicly.

---

## Safety and cleanup

- A failed run can **panic and reboot** the device — that is the realistic
  worst case, not a brick.
- A failed plant leaves a stale timerqueue node. The exploit **parks** instead
  of reaping it; **do not kill the parked process**.
- **Reboot** is the only clean way to remove parked processes and unload
  KernelSU. SELinux stays permissive until the next reboot.
- Back up important data before testing.

---

## Credits

- **[YuKongA](https://github.com/YuKongA/CVE-2026-98260)** — original
  CVE-2026-98260 exploit (MIT).
- **kpgc10kai** — Android porting work and the TimerRoot project.
- **TimerRoot / aurora port** — timer LPE port and KernelSU late-load chain.
- **[zenrgit](https://github.com/zenrgit)** — Realme GT6T `.1320` profile
  offsets (ported from this repo); no other code.
- **[Rikka](https://github.com/RikkaApps/Shizuku)** — Shizuku and Shizuku-API
  (Apache-2.0).
- **KernelSU / KernelSU-Next** — late-load root path (GPL-2.0).

If any credit is missing or misattributed, please open an issue.

---

## License

MIT. The upstream exploit and TimerRoot app code are MIT-licensed; Shizuku is
Apache-2.0 and KernelSU is GPL-2.0. Those components keep their own licenses.

---

## Disclaimer

Not affiliated with Realme, OPPO, Google, KernelSU, or Shizuku. The authors take
no responsibility for data loss, bricked devices, voided warranties, or anything
else that happens to hardware you point this at.
