# 📱 APK Flutter & PairIP Scanner Report

> **Last Updated:** `2026-12-11 05:20:17 UTC`  
> **Data Source:** `morphe-patches.software` | **Full CSV:** [`report.csv`](./report.csv)

## 📂 Reports

- ✅ [**Pure Clean Apps** (`PureCleanApp.md`)](./PureCleanApp.md) — **1496** apps
- 🟡 [**Clean Apps with PairIP Low** (`PairIPLowApp.md`)](./PairIPLowApp.md) — **504** apps
- ⚛️ [**React Native Apps** (`ReactNativeApp.md`)](./ReactNativeApp.md) — **26** clean apps
- ❓ [**Not Found Apps** (`NotFoundApp.md`)](./NotFoundApp.md) — **386** apps

## 📊 Summary Statistics

| Status | Count | Notes |
| :--- | :---: | :--- |
| **Total Scanned Apps** | **3172** | Filtered by `doneAt == null` & `category == null` |
| ✅ [**Pure Clean (No PairIP)**](./PureCleanApp.md) | **1496** | Free of Flutter & PairIP |
| 🟡 [**Clean (PairIP Low)**](./PairIPLowApp.md) | **504** | No `VMRunner` / `libpairipcore.so` (LicenseCheck only) |
| ⚛️ [**React Native (Detected)**](./ReactNativeApp.md) | **62** | Contains `index.android.bundle` / `libreactnativejni.so` / `libhermes.so` (Not skipped) |
| 🐦 **Skipped (Flutter)** | **632** | Contains `libflutter.so` / `flutter_assets` |
| 🛡️ **Skipped (PairIP High)** | **221** | Contains `com.pairip.VMRunner` / `libpairipcore.so` |
| ❓ [**Not Found**](./NotFoundApp.md) | **386** | See full list in [`NotFoundApp.md`](./NotFoundApp.md) |
