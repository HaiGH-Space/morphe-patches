import os
import io
import json
import csv
import zipfile
import threading
import urllib.request
from datetime import datetime, timezone
from concurrent.futures import ThreadPoolExecutor, as_completed
from curl_cffi import requests

API_URL = "https://morphe-patches.software/api/requests"
REPORT_CSV = "report.csv"
README_FILE = "README.md"
NOT_FOUND_FILE = "NotFoundApp.md"
MAX_WORKERS = 10
MAX_ITEMS_PER_RUN = 100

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
    fieldnames = ["id", "pkg", "name", "votes", "status", "is_flutter", "has_pairip", "source"]
    with csv_lock:
        with open(REPORT_CSV, mode="a", newline="", encoding="utf-8") as f:
            writer = csv.DictWriter(f, fieldnames=fieldnames)
            if not file_exists:
                writer.writeheader()
            writer.writerow(data)

def scan_apk_zip(zip_obj, result):
    for file_path in zip_obj.namelist():
        if file_path.endswith("libflutter.so") or file_path.endswith("libapp.so"):
            result["is_flutter"] = True
        if "libpairipcore.so" in file_path or "pairip" in file_path.lower():
            result["has_pairip"] = True
        if file_path.startswith("classes") and file_path.endswith(".dex") and not result["has_pairip"]:
            dex_bytes = zip_obj.read(file_path)
            if b"pairip" in dex_bytes or b"VMRunner" in dex_bytes:
                result["has_pairip"] = True

def check_bytes_in_ram(file_bytes):
    result = {"is_flutter": False, "has_pairip": False, "should_skip": False}
    try:
        with zipfile.ZipFile(io.BytesIO(file_bytes), 'r') as outer_zip:
            scan_apk_zip(outer_zip, result)
            for inner_name in outer_zip.namelist():
                if inner_name.endswith(".apk"):
                    with zipfile.ZipFile(io.BytesIO(outer_zip.read(inner_name)), 'r') as inner_zip:
                        scan_apk_zip(inner_zip, result)
    except zipfile.BadZipFile:
        return None
    result["should_skip"] = result["is_flutter"] or result["has_pairip"]
    return result

def fetch_apk_bytes(package_name):
    session = requests.Session(impersonate="chrome")
    
    # 1. Aptoide API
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

    # 2. APKPure CDN
    for fmt in ["XAPK", "APK"]:
        direct_url = f"https://d.apkpure.net/b/{fmt}/{package_name}?version=latest"
        try:
            file_resp = session.get(direct_url, timeout=60)
            if file_resp.status_code == 200 and "text/html" not in file_resp.headers.get("Content-Type", ""):
                return file_resp.content, f"APKPure_{fmt}"
        except Exception:
            pass

    return None, "NOT_FOUND"

def process_single_item(item):
    pkg = item.get("pkg", "").strip()
    name = item.get("name", "")
    req_id = item.get("id", "")
    votes = item.get("votes", 0)

    row_data = {"id": req_id, "pkg": pkg, "name": name, "votes": votes, "status": "", "is_flutter": "", "has_pairip": "", "source": ""}

    if "flutter" in pkg.lower():
        row_data.update({"is_flutter": True, "has_pairip": False, "status": "SKIPPED (PkgName_Flutter)", "source": "Filter"})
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
    row_data["has_pairip"] = scan_result["has_pairip"]
    row_data["source"] = source

    if scan_result["should_skip"]:
        reasons = [r for r, flag in [("Flutter", scan_result["is_flutter"]), ("PairIP", scan_result["has_pairip"])] if flag]
        row_data["status"] = f"SKIPPED ({'+'.join(reasons)})"
        print(f"[X] DETECTED ({'+'.join(reasons)}): {pkg}", flush=True)
    else:
        row_data["status"] = "CLEAN"
        print(f"[V] CLEAN: {pkg} ({source})", flush=True)

    log_to_csv(row_data)

def generate_markdown_reports():
    """Read report.csv and generate both README.md and NotFoundApp.md"""
    if not os.path.exists(REPORT_CSV):
        return

    rows = []
    with open(REPORT_CSV, mode="r", encoding="utf-8") as f:
        for row in csv.DictReader(f):
            rows.append(row)

    total = len(rows)
    clean_apps = [r for r in rows if r.get("status") == "CLEAN"]
    flutter_apps = [r for r in rows if r.get("is_flutter") == "True"]
    pairip_apps = [r for r in rows if r.get("has_pairip") == "True"]
    not_found_apps = [r for r in rows if r.get("status") == "NOT_FOUND"]

    # Sort both lists by votes descending
    clean_apps.sort(key=lambda x: int(x["votes"]) if str(x.get("votes", "")).isdigit() else 0, reverse=True)
    not_found_apps.sort(key=lambda x: int(x["votes"]) if str(x.get("votes", "")).isdigit() else 0, reverse=True)

    now_str = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")

    # 1. Generate NotFoundApp.md
    nf_lines = [
        "# ❓ Not Found Apps List",
        "",
        f"> **Last Updated:** `{now_str}` | **Back to Main Report:** [`README.md`](./README.md)",
        "",
        f"These **{len(not_found_apps)}** apps were not available via automated Aptoide or APKPure CDN endpoints (may be paid apps, region-locked, or removed from Play Store).",
        "",
        "| # | Votes | App Name | Package Name | Manual Lookup Links |",
        "| :---: | :---: | :--- | :--- | :---: |",
    ]

    for idx, app in enumerate(not_found_apps, 1):
        pkg = app.get("pkg", "").strip()
        name = app.get("name", "").replace("|", "-").strip()
        votes = app.get("votes", 0)
        play_link = f"https://play.google.com/store/apps/details?id={pkg}"
        apkmirror_link = f"https://www.apkmirror.com/?post_type=app_release&searchtype=apk&s={pkg}"
        apkpure_search = f"https://apkpure.com/search?q={pkg}"
        
        nf_lines.append(
            f"| {idx} | **{votes}** | {name} | `{pkg}` | [Play Store]({play_link}) • [APKMirror]({apkmirror_link}) • [APKPure]({apkpure_search}) |"
        )

    with open(NOT_FOUND_FILE, mode="w", encoding="utf-8") as f:
        f.write("\n".join(nf_lines) + "\n")

    # 2. Generate README.md (with reference to NotFoundApp.md)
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
        f"| ✅ **Clean (CLEAN)** | **{len(clean_apps)}** | Free of Flutter & PairIP |",
        f"| 🐦 **Flutter Detected** | **{len(flutter_apps)}** | Contains `libflutter.so` / `libapp.so` |",
        f"| 🛡️ **PairIP Detected** | **{len(pairip_apps)}** | Contains `libpairipcore.so` / `VMRunner` |",
        f"| ❓ **Not Found** | **{len(not_found_apps)}** | See full list in [`NotFoundApp.md`](./NotFoundApp.md) |",
        "",
        f"## ✅ Clean Apps List ({len(clean_apps)} apps - Sorted by Votes)",
        "",
        "| # | Votes | App Name | Package Name | Source | Quick Links |",
        "| :---: | :---: | :--- | :--- | :---: | :---: |",
    ]

    for idx, app in enumerate(clean_apps, 1):
        pkg = app.get("pkg", "").strip()
        name = app.get("name", "").replace("|", "-").strip()
        votes = app.get("votes", 0)
        source = app.get("source") or app.get("file_path") or "Unknown"
        play_link = f"https://play.google.com/store/apps/details?id={pkg}"
        apkpure_link = f"https://d.apkpure.net/b/XAPK/{pkg}?version=latest"
        
        md_lines.append(
            f"| {idx} | **{votes}** | {name} | `{pkg}` | {source} | [Play Store]({play_link}) • [Download XAPK]({apkpure_link}) |"
        )

    with open(README_FILE, mode="w", encoding="utf-8") as f:
        f.write("\n".join(md_lines) + "\n")
    
    print(f"[*] Updated {README_FILE} ({len(clean_apps)} clean) & {NOT_FOUND_FILE} ({len(not_found_apps)} not found)!", flush=True)

def main():
    valid_requests = fetch_requests_from_api()
    if valid_requests:
        valid_requests.sort(key=lambda x: x.get("votes", 0), reverse=True)
        processed_pkgs = load_processed_packages()
        pending_requests = [r for r in valid_requests if r.get("pkg").strip() not in processed_pkgs][:MAX_ITEMS_PER_RUN]

        print(f"[*] Previously scanned: {len(processed_pkgs)} | Queued for this run: {len(pending_requests)}", flush=True)

        with ThreadPoolExecutor(max_workers=MAX_WORKERS) as executor:
            futures = [executor.submit(process_single_item, item) for item in pending_requests]
            for future in as_completed(futures):
                future.result()

    generate_markdown_reports()
    print("=== SCAN BATCH COMPLETED ===", flush=True)

if __name__ == "__main__":
    main()