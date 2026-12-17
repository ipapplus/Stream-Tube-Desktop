# Stream Tube Desktop 1.0.7 — Upstream Integration & Arabic RTL Report

Merged upstream `v1.0.7` into the Arabic RTL edition, preserving all Arabic fixes: full RTL mirroring with bidi isolation, Windows DirectWrite Arabic shaping, Linux cosmic-text RTL glyph ordering, Arabic CLDR metrics, and the fork-targeted updater with strict SHA-256 verification. Arabic catalog: **1065 keys** (18 new `1.0.7` keys translated). New upstream features kept: playback speed slider, caption size/alignment sliders, automatic picture-in-picture, video rotation, hide Home feed, hide video with Undo, and the CJK locale fallback.

---

# Stream Tube Desktop 1.0.6 — Upstream Integration & Arabic RTL Report

This document summarizes the clean integration of [`Avaneesh-Inamdar/Stream-Tube-Desktop`](https://github.com/Avaneesh-Inamdar/Stream-Tube-Desktop) **v1.0.6** (commit `ba5f3e1e280a70e89b3703ba4f64bb147ef78e7e`) with the Arabic RTL edition baseline from commit `3fed2e4a3eb5f3bea80a2505e30f6c54e3794bb8` (**v1.0.5**), published under [`ipapplus/Stream-Tube-Desktop`](https://github.com/ipapplus/Stream-Tube-Desktop).

---

## 1. Summary of Architecture & Merge Scope

| Component | Arabic `1.0.5` Baseline (`3fed2e4`) | Official `1.0.6` Upstream (`ba5f3e1`) | Result in `ipapplus/Stream-Tube-Desktop` (`1.0.6`) |
| --- | --- | --- | --- |
| **GPUI / DirectWrite / WGPU (`vendor/`)** | DirectWrite Arabic fallback & shaping + COSMIC bidi patches (`gpui-pre*`) | Unmodified upstream `gpui-pre*` | Preserved `3fed2e4` `gpui-pre*` patches + `Cargo.toml` / `Cargo.lock` |
| **Metrics & CLDR (`src/metrics.rs`, `src/api/json.rs`)** | Arabic CLDR singular/dual/plural/11+ numeric & relative formatting | Added Polish (`pl`) relative rules & new UI/player hooks | Preserved all Arabic CLDR formatters + kept `ba5f3e1` Polish rules |
| **Localization Engine (`src/i18n.rs`)** | `System` locale detection, `is_rtl()`, `isolate_ltr` / `isolate_rtl`, `apply_component_locale` | Added `Polish` (`pl`), `Spanish (Latin America)` (`es-419`), `Vietnamese` (`vi`) | Integrated `es-419`, `vi`, `pl` into the RTL/bidi engine + updated system-locale unit tests |
| **Arabic Catalog (`src/i18n/locales/ar.json`)** | `1013` keys | Not updated in upstream Arabic | **`1047` keys** (`1012` verbatim preserved, `1` updated, `34` new `1.0.6` keys added), `0` duplicates, full placeholder parity & `pl.json` (`967` keys) coverage |
| **Downloads (`src/downloads.rs`)** | Grapheme-safe Unicode sanitize + `--print after_move:[file] %(filepath)j` | 3-tuple `FORMATS` + `mp4_format` | Merged both cleanly with Unicode filename unit tests |
| **Store (`src/store.rs`)** | `read_settings_file` / `write_settings_file` (`Path`), `history_add` gap-fill, `history_fill_details -> bool`, language round-trip test | `incognito::active()` guard, `blocked_channels`, `smooth_scrolling`, `autoscroll`, `scale` `50–150%`, `8K` / `full_resolution` | Merged cleanly keeping `incognito` guard and all `1.0.6` settings |
| **Updater (`src/updater.rs`)** | `semver` comparison + `sha256` verification targeted at Arabic fork | `remove_dir_all` cleanup in `check_on_startup`, targeted upstream repo | Merged targeting `ipapplus/Stream-Tube-Desktop` + `remove_dir_all` cleanup + fork/upstream rejection unit tests |
| **UI & Player (`src/ui/**`, `src/player/view.rs`)** | Full RTL layout + `menu_forward_chevron` + `back_nav_icon` + bidi isolation | Channel card/menu, `Blocked channels`, `hide_button` accessibility, `scroll_volume_of`, `toggle_pause_with_feedback`, `autoscroll`, `smooth_scrolling`, `miniplayer_on_leave`, `Account` switcher, `Ctrl++/Ctrl+-/Ctrl+0`, `8K`/`full_resolution`, `c-fill`, `A-B repeat` + LTR seekbar markers | Full `1.0.6` feature parity with complete Arabic RTL mirroring and LTR player controls |
| **CI & Installer (`.github/workflows/**`, `installer/streamtube.iss`, `packaging/**`)** | Windows Inno AppId `{6F1D7C1E-5B7A-4C1D-9A55-2E7A0C3B9F41}`, `PrivilegesRequired=lowest` | Updated Release / Windows / Linux / Android workflows | Preserved Windows AppId & per-user install; pointed URLs/metadata to `ipapplus/Stream-Tube-Desktop`; gated Android APK signing cleanly on signing secret presence |

---

## 2. Verification Observed

### Automated Rust Test & Build Verification (Local Windows x64)
- `cargo test --release --locked -p gpui-pre-windows`: **`22 passed; 0 failed; 0 ignored`**
- `cargo test --release --locked`: **`239 passed; 0 failed; 32 ignored`** (covering `i18n`, `metrics`, `direct_write`, `updater`, `downloads`, `store`, `widgets`, `app`, `watch`, `player::view`, and `cargo check --release --locked -q -p gpui-pre` passing with exit code `0`). Note: the upstream codebase retains one `dead_code` compiler warning for test-only `store::is_watched`.
- `git diff --check`: exit code `0` (no trailing whitespace or merge conflict markers).
- Local Windows x64 release build compiled with Rust `1.100.1` (`x86_64-pc-windows-gnu`), WinLibs GCC `16.2.0`, Windows SDK `10.0.26100.3916` `fxc.exe`, locally built Khronos `Vulkan-Loader` `v1.3.296` (`vulkan-1.dll`), `libmpv-2.dll`, and Inno Setup 6 (`StreamTube-1.0.6-setup.exe` & `StreamTube-1.0.6-windows-x64.zip`). Official signed MSVC release installers and `.deb`/`.rpm`/`AppImage`/`.tar.gz`/`.apk` CI builds are produced by GitHub Actions workflows in `.github/workflows/`.

### Live Windows GUI Inspection (Windows 11 Pro x64, 1920x1200 @ 125% DPI, isolated `STREAMTUBE_DATA_DIR`)
- **Arabic (`ar`) RTL**:
  - Top bar, full sidebar, collapsed icon rail, category chips, mixed Arabic+Latin search input and search results.
  - Home cards (`9.1 مليون مشاهدة` / `15 مليون مشاهدة`, Arabic plurals, trailing `×` card dismiss button `لست مهتمًا`, full 11-item card context menu).
  - Settings General (`عام`), `50%–150%` scale dropdown, `1.0.6` `تمرير سلس` & `التمرير التلقائي بزر الفأرة الأوسط` (`نتائج البحث عن «تمرير»`), Player (`المشغّل`), Content filters (`تصفية المحتوى`), Downloads (`التنزيلات` with LTR-isolated path + `yt-dlp` / `FFmpeg`), and About (`حول التطبيق` showing `الإصدار 1.0.6`).
  - Channel page, History (`السجل`), Playlists (`قوائم التشغيل`), Downloads page, and Shorts (`الفيديوهات القصيرة`).
  - Watch page (`freeCodeCamp.org`, `MAX_2`, `AppleTrack`): Arabic view/subscriber/like counts, isolated dates/URLs, LTR player control bar & seekbar, right-click player menu (`تكرار`, `تحديد النقطة A (البداية)`, `تحديد النقطة B (النهاية)`, `وضع الموسيقى`, `ملء نافذة التطبيق`, etc.), and player gear menu (`الدقة`, `سرعة التشغيل`, `الترجمة والنص التوضيحي`, `الإضاءة المحيطة`, `نسبة العرض إلى الارتفاع`, `معادل الصوت`, `الصوت فقط`) with RTL chevrons `<`.
- **English (`en`) LTR Regression Check**:
  - Verified Home (`en-home-ltr`) and Settings General (`en-settings-ltr`) remain mirrored in strict LTR with zero Arabic RTL leakage.

### Known Scope Boundaries (Not Live-Executed Locally)
- Interactive YouTube Google OAuth sign-in, signed-in Watch History sync, comment posting, and signed-in Explore feeds require live user account credentials and were not signed into during isolated verification.
- Linux desktop execution, macOS binaries, and real Android hardware execution are not executed on the Windows build host; cross-platform builds and unit tests are covered by GitHub Actions CI.

---

## 3. Release Verification Instructions

Users installing binaries from [`ipapplus/Stream-Tube-Desktop/releases`](https://github.com/ipapplus/Stream-Tube-Desktop/releases) should verify both the published `SHA256SUMS.txt` checksums and GitHub's Sigstore build provenance attestations:

```powershell
Get-FileHash .\StreamTube-1.0.6-setup.exe -Algorithm SHA256
gh attestation verify .\StreamTube-1.0.6-setup.exe --repo ipapplus/Stream-Tube-Desktop
```

The identical public report is also maintained at [`docs/rtl-audit/public/UPSTREAM-UPDATE-REPORT.md`](docs/rtl-audit/public/UPSTREAM-UPDATE-REPORT.md).
