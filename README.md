# 📱 APK Flutter & PairIP Scanner Report

> **Last Updated:** `2026-12-12 14:39:00 UTC`  
> **Data Source:** `morphe-patches.software` | **Full CSV:** [`report.csv`](./report.csv)

## 📂 Reports

- ✅ [**Pure Clean Apps** (`PureCleanApp.md`)](./PureCleanApp.md) — **1555** apps
- 🟡 [**Clean Apps with PairIP Low** (`PairIPLowApp.md`)](./PairIPLowApp.md) — **520** apps
- ⚛️ [**React Native Apps** (`ReactNativeApp.md`)](./ReactNativeApp.md) — **41** clean apps
- ❓ [**Not Found Apps** (`NotFoundApp.md`)](./NotFoundApp.md) — **407** apps

## 📊 Summary Statistics

| Status | Count | Notes |
| :--- | :---: | :--- |
| **Total Scanned Apps** | **3301** | Filtered by `doneAt == null` & `category == null` |
| ✅ [**Pure Clean (No PairIP)**](./PureCleanApp.md) | **1555** | Free of Flutter & PairIP |
| 🟡 [**Clean (PairIP Low)**](./PairIPLowApp.md) | **520** | No `VMRunner` / `libpairipcore.so` (LicenseCheck only) |
| ⚛️ [**React Native (Detected)**](./ReactNativeApp.md) | **89** | Contains `index.android.bundle` / `libreactnativejni.so` / `libhermes.so` (Not skipped) |
| 🐦 **Skipped (Flutter)** | **656** | Contains `libflutter.so` / `flutter_assets` |
| 🛡️ **Skipped (PairIP High)** | **230** | Contains `com.pairip.VMRunner` / `libpairipcore.so` |
| ❓ [**Not Found**](./NotFoundApp.md) | **407** | See full list in [`NotFoundApp.md`](./NotFoundApp.md) |
