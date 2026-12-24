# 📱 APK Flutter & PairIP Scanner

[![Web Dashboard](https://img.shields.io/badge/Web_Dashboard-Live-brightgreen?style=for-the-badge&logo=github)](https://haigh-space.github.io/morphe-patches/)

> **Live Dashboard:** [https://haigh-space.github.io/morphe-patches/](https://haigh-space.github.io/morphe-patches/)  
> **Last Updated:** `2026-12-24 15:05:05 UTC`  
> **Data Source:** `morphe-patches.software` | **Full CSV:** [`report.csv`](./report.csv)

Automated scanner for analyzing Morphe open requests to detect **Flutter**, **React Native**, and **PairIP** protection levels in Android APKs.

## 📊 Summary Statistics

| Category | Count | Description / Notes |
| :--- | :---: | :--- |
| **Total Scanned Apps** | **2990** | Filtered by `doneAt == null` & `category == null` |
| ✅ **Pure Clean (No PairIP)** | **1345** | Free of Flutter & PairIP |
| 🟡 **Clean (PairIP Low)** | **491** | Basic `com.pairip` references only (No `VMRunner` / `libpairipcore.so`) |
| ⚛️ **React Native** | **178** | Contains `index.android.bundle` / `libreactnativejni.so` / `libhermes.so` |
| 🐦 **Skipped (Flutter)** | **629** | Contains `libflutter.so` / `flutter_assets` |
| 🛡️ **Skipped (PairIP High)** | **205** | Contains `com.pairip.VMRunner` / `libpairipcore.so` |
| ❓ **Not Found** | **388** | Not available on automated APKPure / Aptoide endpoints |

---
👉 **Explore the full interactive dashboard, search apps, and view history trends at [haigh-space.github.io/morphe-patches](https://haigh-space.github.io/morphe-patches/)**
