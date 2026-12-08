# 📱 APK Flutter & PairIP Scanner Report

> **Last Updated:** `2026-12-08 10:28:03 UTC`  
> **Data Source:** `morphe-patches.software` | **Full CSV:** [`report.csv`](./report.csv)

## 📂 Reports

- ✅ [**Pure Clean Apps** (`PureCleanApp.md`)](./PureCleanApp.md) — **1396** apps
- 🟡 [**Clean Apps with PairIP Low** (`PairIPLowApp.md`)](./PairIPLowApp.md) — **457** apps
- ⚛️ [**React Native Apps** (`ReactNativeApp.md`)](./ReactNativeApp.md) — **5** clean apps
- ❓ [**Not Found Apps** (`NotFoundApp.md`)](./NotFoundApp.md) — **358** apps

## 📊 Summary Statistics

| Status | Count | Notes |
| :--- | :---: | :--- |
| **Total Scanned Apps** | **2925** | Filtered by `doneAt == null` & `category == null` |
| ✅ [**Pure Clean (No PairIP)**](./PureCleanApp.md) | **1396** | Free of Flutter & PairIP |
| 🟡 [**Clean (PairIP Low)**](./PairIPLowApp.md) | **457** | No `VMRunner` / `libpairipcore.so` (LicenseCheck only) |
| ⚛️ [**React Native (Detected)**](./ReactNativeApp.md) | **12** | Contains `index.android.bundle` / `libreactnativejni.so` / `libhermes.so` (Not skipped) |
| 🐦 **Skipped (Flutter)** | **573** | Contains `libflutter.so` / `flutter_assets` |
| 🛡️ **Skipped (PairIP High)** | **203** | Contains `com.pairip.VMRunner` / `libpairipcore.so` |
| ❓ [**Not Found**](./NotFoundApp.md) | **358** | See full list in [`NotFoundApp.md`](./NotFoundApp.md) |
