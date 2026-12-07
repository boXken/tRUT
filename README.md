# tRUT — Realme GT6T Timer Root Front-End

A small Android front-end that drives the **CVE-2026-98260** POSIX CPU-timer
local privilege-escalation PoC on the **Realme GT6T**.

The exploit itself lives in the backend repository
([`timerROOT_GT6T/timer`](https://github.com/boXken/timerROOT_GT6T/tree/main/timer));
this app is only the controller. It deploys the prebuilt exploit binary for your
kernel, runs it through **Shizuku** (shell UID), and streams the output to an
on-screen console.

> **Note:** the C source and binary under `app/src/main/assets/` are **not
> tracked** by this repository (see `.gitignore`). They come from
> [`timerROOT_GT6T/timer`](https://github.com/boXken/timerROOT_GT6T/tree/main/timer)
> — specifically `timer/gt6t_1320.c` / the AArch64 `fps1320` build.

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
| Realme GT6T | Kernel `6.1.141` (build .1200) or `6.1.157` (build .1310 / .1320) |
| Android 10+ | `minSdk 29` |
| [Shizuku](https://shizuku.rikka.app/) | Installed, server started, permission granted to tRUT |
| KernelSU (or a fork) | Installed so the late-load chain can hand off root |

---

## Download

The signed release APK is committed to this repository:

**[⬇ tRUT-v1.2.apk](https://github.com/boXken/tRUT/raw/master/release/tRUT-v1.2.apk)**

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
| **Target** | `fps target` | Detect kernel, print profile and timer site. No writes. |
| **Probe** | `fps probe` | Run the page-type probe only. |
| **Fake** | `fps fake` | Full fake-cred + KernelSU late-load chain. |

Enable **Detached mode** to run `fake` via `nohup` and use **Fetch Log File**
to read `/data/local/tmp/fps_fake.log`.

---

## Supported kernels

| Profile | Kernel release | Page size |
|---|---|---|
| `gt6t-1200` | `6.1.141-android14-11-o-gf61012bbfa24` | 4K |
| `gt6t-1310` | `6.1.157-android14-11-o-g00d81d97d759` | 4K |
| `gt6t-1320` | `6.1.157-android14-11-o-g81a959b30460` | 4K |

If the kernel release matches none of these profiles, the triple-profile
`fps1320` binary prints a clear *unsupported kernel* message and exits
without touching the kernel.

---

## How it works

1. `BinaryDeployer` reads `uname -r` through the Shizuku `UserService`.
2. It deploys the single triple-profile asset (`fps1320`) to
   `/data/local/tmp/fps1320` with `chmod 755`; the binary selects the matching
   profile for .1200, .1310 or .1320 itself.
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
│       │   ├── fps1320      # triple-profile binary (.1200/.1310/.1320)
│       │   └── timer.c      # local copy of timer/gt6t_1320.c
│       ├── java/com/fsp/trut/
│       │   ├── MainActivity.kt
│       │   ├── shizuku/     # Shizuku manager, user service, deployer, executor
│       │   └── ui/          # ViewModel + Compose theme
│       └── aidl/            # IUserService
├── gradle/                  # wrapper + version catalog
├── release/
│   └── tRUT-v1.2.apk        # signed release artifact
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
