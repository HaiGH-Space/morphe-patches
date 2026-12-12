# 📱 APK Flutter & PairIP Scanner Report

> **Last Updated:** `2026-12-12 01:00:40 UTC`  
> **Data Source:** `morphe-patches.software` | **Full CSV:** [`report.csv`](./report.csv)

## 📂 Reports

- ✅ [**Pure Clean Apps** (`PureCleanApp.md`)](./PureCleanApp.md) — **1524** apps
- 🟡 [**Clean Apps with PairIP Low** (`PairIPLowApp.md`)](./PairIPLowApp.md) — **511** apps
- ⚛️ [**React Native Apps** (`ReactNativeApp.md`)](./ReactNativeApp.md) — **37** clean apps
- ❓ [**Not Found Apps** (`NotFoundApp.md`)](./NotFoundApp.md) — **398** apps

## 📊 Summary Statistics

| Status | Count | Notes |
| :--- | :---: | :--- |
| **Total Scanned Apps** | **3234** | Filtered by `doneAt == null` & `category == null` |
| ✅ [**Pure Clean (No PairIP)**](./PureCleanApp.md) | **1524** | Free of Flutter & PairIP |
| 🟡 [**Clean (PairIP Low)**](./PairIPLowApp.md) | **511** | No `VMRunner` / `libpairipcore.so` (LicenseCheck only) |
| ⚛️ [**React Native (Detected)**](./ReactNativeApp.md) | **78** | Contains `index.android.bundle` / `libreactnativejni.so` / `libhermes.so` (Not skipped) |
| 🐦 **Skipped (Flutter)** | **641** | Contains `libflutter.so` / `flutter_assets` |
| 🛡️ **Skipped (PairIP High)** | **227** | Contains `com.pairip.VMRunner` / `libpairipcore.so` |
| ❓ [**Not Found**](./NotFoundApp.md) | **398** | See full list in [`NotFoundApp.md`](./NotFoundApp.md) |
