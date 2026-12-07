import os
import io
import re
import json
import csv
import zipfile
import threading
import urllib.request
from datetime import datetime, timezone
from concurrent.futures import ThreadPoolExecutor, as_completed
from curl_cffi import requests
import sys

API_URL = "https://morphe-patches.software/api/requests"
REPORT_CSV = "report.csv"
README_FILE = "README.md"
NOT_FOUND_FILE = "NotFoundApp.md"
MAX_WORKERS = 10
MAX_ITEMS_PER_RUN = 500

csv_lock = threading.Lock()

def fetch_requests_from_api():
    print(f"[*] Fetching requests from {API_URL}...", flush=True)
    req = urllib.request.Request(API_URL, headers={"User-Agent": "Mozilla/5.0"})
    try:
        with urllib.request.urlopen(req, timeout=30) as response:
            data = json.loads(response.read().decode("utf-8"))
    except Exception as e:
        print(f"[-] Error fetching API: {e}", flush=True)
        return []

    requests_list = data.get("requests", [])
    filtered_requests = [
        item for item in requests_list
        if not item.get("doneAt") and item.get("category") is None and item.get("pkg")
    ]
    print(f"[*] Filtered {len(filtered_requests)} open requests out of {len(requests_list)} total.", flush=True)
    return filtered_requests

def load_processed_packages():
    processed = set()
    if os.path.exists(REPORT_CSV):
        with open(REPORT_CSV, mode="r", encoding="utf-8") as f:
            for row in csv.DictReader(f):
                if row.get("pkg"):
                    processed.add(row["pkg"].strip())
    return processed

def log_to_csv(data):
    file_exists = os.path.exists(REPORT_CSV)
    fieldnames = ["id", "pkg", "name", "icon", "votes", "status", "is_flutter", "is_react_native", "pairip_level", "source"]
    with csv_lock:
        with open(REPORT_CSV, mode="a", newline="", encoding="utf-8") as f:
            writer = csv.DictWriter(f, fieldnames=fieldnames)
            if not file_exists:
                writer.writeheader()
            writer.writerow(data)

def scan_apk_zip(zip_obj, result):
    """Phân loại Flutter và phân cấp PairIP (HIGH: VMRunner/libpairipcore | LOW: LicenseCheck)"""
    for file_path in zip_obj.namelist():
        lower_path = file_path.lower()

        # 1. Dấu hiệu Flutter
        if (
            lower_path.endswith("libflutter.so")
            or lower_path.endswith("libapp.so")
            or "flutter_assets/" in lower_path
        ):
            result["is_flutter"] = True

        # 1b. Dấu hiệu React Native
        if (
            lower_path.endswith("index.android.bundle")
            or lower_path.endswith("libreactnativejni.so")
            or lower_path.endswith("libhermes.so")
        ):
            result["is_react_native"] = True

        # 2. PairIP MỨC CAO (libpairipcore.so trong split config.<arch>.apk)
        if "libpairipcore.so" in lower_path:
            result["pairip_high"] = True
        elif "pairip" in lower_path:
            result["pairip_low"] = True

        # 3. PairIP trong AndroidManifest.xml (thường là LicenseCheck -> mức thấp)
        if file_path == "AndroidManifest.xml":
            manifest_bytes = zip_obj.read(file_path)
            if b"pairip" in manifest_bytes or "pairip".encode("utf-16le") in manifest_bytes:
                result["pairip_low"] = True

        # 4. Quét classes*.dex để phân biệt VMRunner (HIGH) vs LicenseCheck (LOW)
        if file_path.startswith("classes") and file_path.endswith(".dex"):
            dex_bytes = zip_obj.read(file_path)
            
            # Chỉ sợ com.pairip.VMRunner hoặc libpairipcore
            if (
                b"com/pairip/VMRunner" in dex_bytes
                or b"Lcom/pairip/VMRunner;" in dex_bytes
                or b"pairipcore" in dex_bytes
            ):
                result["pairip_high"] = True
            elif (
                b"com/pairip/" in dex_bytes
                or b"Lcom/pairip/" in dex_bytes
            ):
                result["pairip_low"] = True

            if not result["is_flutter"] and b"io/flutter/embedding/" in dex_bytes:
                result["is_flutter"] = True

            if not result["is_react_native"] and b"com/facebook/react/" in dex_bytes:
                result["is_react_native"] = True

def check_bytes_in_ram(file_bytes):
    result = {
        "is_flutter": False,
        "is_react_native": False,
        "pairip_high": False,
        "pairip_low": False,
        "pairip_level": "NONE",
        "should_skip": False,
    }
    try:
        with zipfile.ZipFile(io.BytesIO(file_bytes), "r") as outer_zip:
            scan_apk_zip(outer_zip, result)
            for inner_name in outer_zip.namelist():
                if inner_name.lower().endswith(".apk"):
                    try:
                        inner_bytes = outer_zip.read(inner_name)
                        with zipfile.ZipFile(io.BytesIO(inner_bytes), "r") as inner_zip:
                            scan_apk_zip(inner_zip, result)
                    except (zipfile.BadZipFile, NotImplementedError):
                        # Nếu file split APK dùng thuật toán nén đặc biệt (Deflate64/Zstd)
                        # Quét trực tiếp trên dữ liệu thô của outer_zip nếu có thể
                        pass
    except (zipfile.BadZipFile, NotImplementedError):
        return None

    # Quét bổ sung trực tiếp trên raw bytes của toàn bộ gói (bắt dính tên file/chuỗi chưa nén)
    if b"libpairipcore.so" in file_bytes or b"com/pairip/VMRunner" in file_bytes:
        result["pairip_high"] = True
    elif b"pairip" in file_bytes and not result["pairip_high"]:
        result["pairip_low"] = True

    if b"libflutter.so" in file_bytes or b"libapp.so" in file_bytes:
        result["is_flutter"] = True

    if b"libreactnativejni.so" in file_bytes or b"index.android.bundle" in file_bytes:
        result["is_react_native"] = True

    if result["pairip_high"]:
        result["pairip_level"] = "HIGH"
    elif result["pairip_low"]:
        result["pairip_level"] = "LOW"
    else:
        result["pairip_level"] = "NONE"

    result["should_skip"] = result["is_flutter"] or result["pairip_high"]
    return result

def fetch_apk_bytes(package_name):
    session = requests.Session(impersonate="chrome")

    # 1. Ưu tiên APKPure CDN trước để lấy đúng bản mới nhất (giống bản tải tay)
    for fmt in ["XAPK", "APK"]:
        direct_url = f"https://d.apkpure.net/b/{fmt}/{package_name}?version=latest"
        try:
            file_resp = session.get(direct_url, timeout=60)
            if (
                file_resp.status_code == 200
                and len(file_resp.content) > 50000  # Tránh trang lỗi HTML nhỏ
                and "text/html" not in file_resp.headers.get("Content-Type", "")
            ):
                return file_resp.content, f"APKPure_{fmt}"
        except Exception:
            pass

    # 2. Dự phòng: Aptoide API (nếu APKPure không có)
    try:
        resp = session.get(f"https://ws75.aptoide.com/api/7/app/getMeta?package_name={package_name}", timeout=15)
        if resp.status_code == 200:
            data = resp.json()
            if data.get("info", {}).get("status") == "OK":
                dl_url = data.get("data", {}).get("file", {}).get("path")
                if dl_url:
                    file_resp = session.get(dl_url, timeout=90)
                    if file_resp.status_code == 200:
                        return file_resp.content, "Aptoide"
    except Exception:
        pass

    return None, "NOT_FOUND"

def fetch_play_store_icon(pkg):
    """Fallback lấy icon URL từ trang Play Store (og:image) nếu API không có."""
    url = f"https://play.google.com/store/apps/details?id={pkg}"
    try:
        resp = requests.get(url, impersonate="chrome110", timeout=10)
        if resp.status_code == 200:
            m = re.search(r'<meta[^>]+property=["\']og:image["\'][^>]+content=["\']([^"\']+)["\']', resp.text)
            if m:
                return m.group(1).strip()
    except Exception:
        pass
    return ""

def process_single_item(item):
    pkg = item.get("pkg", "").strip()
    name = item.get("name", "")
    icon = (item.get("icon") or "").strip()
    if not icon:
        icon = fetch_play_store_icon(pkg)
    req_id = item.get("id", "")
    votes = item.get("votes", 0)

    row_data = {"id": req_id, "pkg": pkg, "name": name, "icon": icon, "votes": votes, "status": "", "is_flutter": "", "is_react_native": "", "pairip_level": "", "source": ""}

    if "flutter" in pkg.lower():
        row_data.update({"is_flutter": True, "pairip_level": "NONE", "status": "SKIPPED (PkgName_Flutter)", "source": "Filter"})
        print(f"[X] FAST SKIP (PkgName): {pkg}", flush=True)
        log_to_csv(row_data)
        return

    file_bytes, source = fetch_apk_bytes(pkg)
    if not file_bytes:
        row_data.update({"status": "NOT_FOUND", "source": source})
        print(f"[-] NOT FOUND: {pkg}", flush=True)
        log_to_csv(row_data)
        return

    scan_result = check_bytes_in_ram(file_bytes)
    del file_bytes

    if not scan_result:
        row_data.update({"status": "CORRUPT_ZIP", "source": source})
        log_to_csv(row_data)
        return

    row_data["is_flutter"] = scan_result["is_flutter"]
    row_data["is_react_native"] = scan_result["is_react_native"]
    row_data["pairip_level"] = scan_result["pairip_level"]
    row_data["source"] = source

    if scan_result["should_skip"]:
        reasons = []
        if scan_result["is_flutter"]:
            reasons.append("Flutter")
        if scan_result["pairip_high"]:
            reasons.append("PairIP_VMRunner")
        row_data["status"] = f"SKIPPED ({'+'.join(reasons)})"
        print(f"[X] SKIPPED ({'+'.join(reasons)}): {pkg}", flush=True)
    else:
        if scan_result["pairip_level"] == "LOW":
            row_data["status"] = "CLEAN_PAIRIP_LOW"
            print(f"[V] CLEAN (PairIP Low): {pkg} ({source})", flush=True)
        else:
            row_data["status"] = "CLEAN"
            print(f"[V] CLEAN: {pkg} ({source})", flush=True)

    log_to_csv(row_data)

def generate_markdown_reports():
    """Read report.csv and generate README.md (with PairIP Low section) and NotFoundApp.md"""
    if not os.path.exists(REPORT_CSV):
        return

    rows = []
    with open(REPORT_CSV, mode="r", encoding="utf-8") as f:
        for row in csv.DictReader(f):
            rows.append(row)

    total = len(rows)
    pure_clean_apps = [r for r in rows if r.get("status") == "CLEAN"]
    pairip_low_apps = [r for r in rows if r.get("status") == "CLEAN_PAIRIP_LOW"]
    react_native_apps = [r for r in rows if r.get("is_react_native") == "True"]
    clean_rn_apps = [r for r in react_native_apps if r.get("status") in ("CLEAN", "CLEAN_PAIRIP_LOW")]
    flutter_apps = [r for r in rows if r.get("is_flutter") == "True"]
    pairip_high_apps = [r for r in rows if r.get("pairip_level") == "HIGH"]
    not_found_apps = [r for r in rows if r.get("status") == "NOT_FOUND"]

    # Sort all lists by votes descending
    for lst in (pure_clean_apps, pairip_low_apps, clean_rn_apps, not_found_apps):
        lst.sort(key=lambda x: int(x["votes"]) if str(x.get("votes", "")).isdigit() else 0, reverse=True)

    now_str = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")

    # 1. Generate NotFoundApp.md
    nf_lines = [
        "# ❓ Not Found Apps List",
        "",
        f"> **Last Updated:** `{now_str}` | **Back to Main Report:** [`README.md`](./README.md)",
        "",
        f"These **{len(not_found_apps)}** apps were not available via automated Aptoide or APKPure CDN endpoints.",
        "",
        "<details open>",
        f"<summary><strong>❓ Not Found Apps ({len(not_found_apps)} apps)</strong></summary>",
        "",
        "| # | Icon | Votes | App Name | Package Name | Manual Lookup Links |",
        "| :---: | :---: | :---: | :--- | :--- | :---: |",
    ]

    for idx, app in enumerate(not_found_apps, 1):
        pkg = app.get("pkg", "").strip()
        pkg_display = pkg.replace(".", ".\u200b")
        name = app.get("name", "").replace("|", "-").strip()
        icon = (app.get("icon") or "").strip()
        icon_cell = f'<img src="{icon}" width="32" height="32" alt="">' if icon else "-"
        votes = app.get("votes", 0)
        play_link = f"https://play.google.com/store/apps/details?id={pkg}"
        apkmirror_link = f"https://www.apkmirror.com/?post_type=app_release&searchtype=apk&s={pkg}"
        apkpure_search = f"https://apkpure.com/search?q={pkg}"
        nf_lines.append(
            f"| {idx} | {icon_cell} | **{votes}** | {name} | `{pkg_display}` | [Play Store]({play_link}) • [APKMirror]({apkmirror_link}) • [APKPure]({apkpure_search}) |"
        )

    nf_lines.extend(["", "</details>"])

    with open(NOT_FOUND_FILE, mode="w", encoding="utf-8") as f:
        f.write("\n".join(nf_lines) + "\n")

    # 2. Generate README.md
    md_lines = [
        "# 📱 APK Flutter & PairIP Scanner Report",
        "",
        f"> **Last Updated:** `{now_str}`  ",
        f"> **Data Source:** `morphe-patches.software` | **Full CSV:** [`report.csv`](./report.csv) | **Not Found List:** [`NotFoundApp.md`](./NotFoundApp.md)",
        "",
        "## 📊 Summary Statistics",
        "",
        "| Status | Count | Notes |",
        "| :--- | :---: | :--- |",
        f"| **Total Scanned Apps** | **{total}** | Filtered by `doneAt == null` & `category == null` |",
        f"| ✅ **Pure Clean (No PairIP)** | **{len(pure_clean_apps)}** | Free of Flutter & PairIP |",
        f"| 🟡 **Clean (PairIP Low)** | **{len(pairip_low_apps)}** | No `VMRunner` / `libpairipcore.so` (LicenseCheck only) |",
        f"| ⚛️ **React Native (Detected)** | **{len(react_native_apps)}** | Contains `index.android.bundle` / `libreactnativejni.so` / `libhermes.so` (Not skipped) |",
        f"| 🐦 **Skipped (Flutter)** | **{len(flutter_apps)}** | Contains `libflutter.so` / `flutter_assets` |",
        f"| 🛡️ **Skipped (PairIP High)** | **{len(pairip_high_apps)}** | Contains `com.pairip.VMRunner` / `libpairipcore.so` |",
        f"| ❓ **Not Found** | **{len(not_found_apps)}** | See full list in [`NotFoundApp.md`](./NotFoundApp.md) |",
        "",
        "<details open>",
        f"<summary><h2>✅ Pure Clean Apps ({len(pure_clean_apps)} apps - Sorted by Votes)</h2></summary>",
        "",
        "| # | Icon | Votes | App Name | Package Name | Source | Quick Links |",
        "| :---: | :---: | :---: | :--- | :--- | :---: | :---: |",
    ]

    for idx, app in enumerate(pure_clean_apps, 1):
        pkg = app.get("pkg", "").strip()
        pkg_display = pkg.replace(".", ".\u200b")
        name = app.get("name", "").replace("|", "-").strip()
        icon = (app.get("icon") or "").strip()
        icon_cell = f'<img src="{icon}" width="32" height="32" alt="">' if icon else "-"
        votes = app.get("votes", 0)
        source = app.get("source") or "Unknown"
        play_link = f"https://play.google.com/store/apps/details?id={pkg}"
        apkpure_link = f"https://d.apkpure.net/b/XAPK/{pkg}?version=latest"
        md_lines.append(
            f"| {idx} | {icon_cell} | **{votes}** | {name} | `{pkg_display}` | {source} | [Play Store]({play_link}) • [Download XAPK]({apkpure_link}) |"
        )

    # Mục riêng cho PairIP Low
    md_lines.extend([
        "",
        "</details>",
        "",
        "<details open>",
        f"<summary><h2>🟡 Clean Apps with PairIP Low ({len(pairip_low_apps)} apps - No VMRunner)</h2></summary>",
        "",
        "> These apps contain basic `com.pairip` references (e.g. `LicenseClient`) without `com.pairip.VMRunner` or `libpairipcore.so`.",
        "",
        "| # | Icon | Votes | App Name | Package Name | Source | Quick Links |",
        "| :---: | :---: | :---: | :--- | :--- | :---: | :---: |",
    ])

    for idx, app in enumerate(pairip_low_apps, 1):
        pkg = app.get("pkg", "").strip()
        pkg_display = pkg.replace(".", ".\u200b")
        name = app.get("name", "").replace("|", "-").strip()
        icon = (app.get("icon") or "").strip()
        icon_cell = f'<img src="{icon}" width="32" height="32" alt="">' if icon else "-"
        votes = app.get("votes", 0)
        source = app.get("source") or "Unknown"
        play_link = f"https://play.google.com/store/apps/details?id={pkg}"
        apkpure_link = f"https://d.apkpure.net/b/XAPK/{pkg}?version=latest"
        md_lines.append(
            f"| {idx} | {icon_cell} | **{votes}** | {name} | `{pkg_display}` | {source} | [Play Store]({play_link}) • [Download XAPK]({apkpure_link}) |"
        )

    md_lines.extend(["", "</details>"])

    # Mục riêng cho React Native (không bị skip)
    md_lines.extend([
        "",
        "<details open>",
        f"<summary><h2>⚛️ React Native Apps ({len(clean_rn_apps)} clean apps)</h2></summary>",
        "",
        "> These clean apps use React Native (`index.android.bundle`, `libreactnativejni.so`, `libhermes.so`, or `com/facebook/react/`).",
        "",
        "| # | Icon | Votes | App Name | Package Name | Source | Quick Links |",
        "| :---: | :---: | :---: | :--- | :--- | :---: | :---: |",
    ])

    for idx, app in enumerate(clean_rn_apps, 1):
        pkg = app.get("pkg", "").strip()
        pkg_display = pkg.replace(".", ".\u200b")
        name = app.get("name", "").replace("|", "-").strip()
        icon = (app.get("icon") or "").strip()
        icon_cell = f'<img src="{icon}" width="32" height="32" alt="">' if icon else "-"
        votes = app.get("votes", 0)
        source = app.get("source") or "Unknown"
        play_link = f"https://play.google.com/store/apps/details?id={pkg}"
        apkpure_link = f"https://d.apkpure.net/b/XAPK/{pkg}?version=latest"
        md_lines.append(
            f"| {idx} | {icon_cell} | **{votes}** | {name} | `{pkg_display}` | {source} | [Play Store]({play_link}) • [Download XAPK]({apkpure_link}) |"
        )

    md_lines.extend(["", "</details>"])

    with open(README_FILE, mode="w", encoding="utf-8") as f:
        f.write("\n".join(md_lines) + "\n")
    
    print(f"[*] Updated {README_FILE} ({len(pure_clean_apps)} pure clean, {len(pairip_low_apps)} pairip low) & {NOT_FOUND_FILE}!", flush=True)

def test_specific_packages(pkg_list):
    """Chạy test nhanh danh sách package truyền từ dòng lệnh, không ghi đè report.csv"""
    print(f"=== TEST MODE: Scanning {len(pkg_list)} package(s) ===", flush=True)
    for pkg in pkg_list:
        pkg = pkg.strip()
        if not pkg:
            continue
        print(f"\n[*] Testing: {pkg}", flush=True)
        
        if "flutter" in pkg.lower():
            print("    -> Result: SKIPPED (PkgName_Flutter)")
            continue

        file_bytes, source = fetch_apk_bytes(pkg)
        if not file_bytes:
            print(f"    -> Result: NOT_FOUND ({source})")
            continue

        print(f"    -> Downloaded from: {source} ({len(file_bytes) / (1024*1024):.2f} MB)")
        res = check_bytes_in_ram(file_bytes)
        del file_bytes

        if not res:
            print("    -> Result: CORRUPT_ZIP")
            continue

        print(f"    -> Is Flutter:   {res['is_flutter']}")
        print(f"    -> Is React Native: {res['is_react_native']}")
        print(f"    -> PairIP Level: {res['pairip_level']} (High={res['pairip_high']}, Low={res['pairip_low']})")
        print(f"    -> Final Action: {'SKIP (NÉ)' if res['should_skip'] else 'KEEP (SẠCH)'}")

def load_existing_cache():
    """Đọc toàn bộ report.csv cũ vào dict {pkg: row_data} để làm cache"""
    cache = {}
    if os.path.exists(REPORT_CSV):
        with open(REPORT_CSV, mode="r", encoding="utf-8") as f:
            for row in csv.DictReader(f):
                pkg = row.get("pkg", "").strip()
                if pkg:
                    cache[pkg] = row
    return cache

def rewrite_synced_csv(synced_rows):
    """Ghi đè lại toàn bộ report.csv chỉ giữ các app còn open và cập nhật votes mới nhất"""
    fieldnames = ["id", "pkg", "name", "icon", "votes", "status", "is_flutter", "is_react_native", "pairip_level", "source"]
    with csv_lock:
        with open(REPORT_CSV, mode="w", newline="", encoding="utf-8") as f:
            writer = csv.DictWriter(f, fieldnames=fieldnames)
            writer.writeheader()
            writer.writerows(synced_rows)

def main():
    if len(sys.argv) > 1:
        test_specific_packages(sys.argv[1:])
        return

    # 1. Lấy danh sách các app CHƯA XONG (not doneAt & category is None) mới nhất từ API
    valid_requests = fetch_requests_from_api()
    if not valid_requests:
        print("[-] API returned empty or failed. Keeping existing reports intact.", flush=True)
        return

    # Tạo map các pkg đang open hôm nay
    active_map = {r.get("pkg").strip(): r for r in valid_requests}

    # 2. Đọc cache từ report.csv cũ & loại bỏ ngay những app đã có doneAt (không còn trong active_map)
    old_cache = load_existing_cache()
    synced_rows = []
    removed_count = 0

    for pkg, old_row in old_cache.items():
        if pkg in active_map:
            # App vẫn còn open -> giữ nguyên kết quả quét cũ, nhưng cập nhật votes & name mới nhất!
            fresh_item = active_map[pkg]
            old_row["votes"] = fresh_item.get("votes", old_row.get("votes", 0))
            old_row["name"] = fresh_item.get("name", old_row.get("name", ""))
            old_row["icon"] = (fresh_item.get("icon") or old_row.get("icon") or "").strip()
            synced_rows.append(old_row)
        else:
            # App đã có doneAt hoặc đã được phân loại category -> loại bỏ!
            removed_count += 1

    # Ghi đè lại report.csv sạch sẽ trước khi quét đợt mới
    rewrite_synced_csv(synced_rows)
    print(f"[*] Synced with API: Kept {len(synced_rows)} cached apps | Removed {removed_count} completed (doneAt) apps.", flush=True)

    # 3. Lọc ra các app hoàn toàn mới chưa từng quét
    cached_pkgs = set(r["pkg"].strip() for r in synced_rows)
    pending_requests = [r for r in valid_requests if r.get("pkg").strip() not in cached_pkgs]
    pending_requests.sort(key=lambda x: x.get("votes", 0), reverse=True)
    pending_requests = pending_requests[:MAX_ITEMS_PER_RUN]

    print(f"[*] Queued for scanning this run: {len(pending_requests)}", flush=True)

    with ThreadPoolExecutor(max_workers=MAX_WORKERS) as executor:
        futures = [executor.submit(process_single_item, item) for item in pending_requests]
        for future in as_completed(futures):
            future.result()

    # 4. Xuất lại README.md và NotFoundApp.md từ dữ liệu đã đồng bộ
    generate_markdown_reports()
    print("=== SCAN & SYNC COMPLETED ===", flush=True)

if __name__ == "__main__":
    main()