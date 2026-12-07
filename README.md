# 📱 APK Flutter & PairIP Scanner Report

> **Last Updated:** `2026-12-07 11:00:00 UTC`  
> **Data Source:** `morphe-patches.software` | **Full CSV:** [`report.csv`](./report.csv)

## 📂 Reports

- ✅ [**Pure Clean Apps** (`PureCleanApp.md`)](./PureCleanApp.md) — **1372** apps
- 🟡 [**Clean Apps with PairIP Low** (`PairIPLowApp.md`)](./PairIPLowApp.md) — **446** apps
- ⚛️ [**React Native Apps** (`ReactNativeApp.md`)](./ReactNativeApp.md) — **0** clean apps
- ❓ [**Not Found Apps** (`NotFoundApp.md`)](./NotFoundApp.md) — **347** apps

## 📊 Summary Statistics

| Status | Count | Notes |
| :--- | :---: | :--- |
| **Total Scanned Apps** | **2860** | Filtered by `doneAt == null` & `category == null` |
| ✅ [**Pure Clean (No PairIP)**](./PureCleanApp.md) | **1372** | Free of Flutter & PairIP |
| 🟡 [**Clean (PairIP Low)**](./PairIPLowApp.md) | **446** | No `VMRunner` / `libpairipcore.so` (LicenseCheck only) |
| ⚛️ [**React Native (Detected)**](./ReactNativeApp.md) | **0** | Contains `index.android.bundle` / `libreactnativejni.so` / `libhermes.so` (Not skipped) |
| 🐦 **Skipped (Flutter)** | **556** | Contains `libflutter.so` / `flutter_assets` |
| 🛡️ **Skipped (PairIP High)** | **201** | Contains `com.pairip.VMRunner` / `libpairipcore.so` |
| ❓ [**Not Found**](./NotFoundApp.md) | **347** | See full list in [`NotFoundApp.md`](./NotFoundApp.md) |
