import csv
import json
import os
import urllib.request
from datetime import datetime, timezone


def _parse_bool(val):
    return str(val).strip().lower() == "true"


def _parse_int(val, default=0):
    try:
        return int(str(val).strip())
    except (ValueError, TypeError):
        return default


def _parse_created(val):
    if not val:
        return ""
    val_str = str(val).strip()
    if not val_str:
        return ""
    if "T" in val_str:
        return val_str
    try:
        ts = float(val_str)
        if ts <= 0:
            return ""
        if ts > 1e11:
            ts = ts / 1000.0
        dt = datetime.fromtimestamp(ts, tz=timezone.utc)
        return dt.strftime("%Y-%m-%dT%H:%M:%SZ")
    except (ValueError, TypeError, OverflowError):
        return val_str


def fetch_created_map_from_api():
    url = "https://morphe-patches.software/api/requests"
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
        with urllib.request.urlopen(req, timeout=15) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            requests_list = data.get("requests", [])
            return {item.get("pkg").strip(): item.get("created") for item in requests_list if item.get("pkg") and item.get("created")}
    except Exception as e:
        print(f"[-] Could not fetch created from API: {e}")
        return {}


def load_apps_from_csv(csv_path="report.csv"):
    """Read report.csv and return normalized app records sorted by votes descending."""
    if not os.path.exists(csv_path):
        return []

    created_map = fetch_created_map_from_api()

    apps = []
    updated_rows = []
    fieldnames = []

    with open(csv_path, mode="r", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        fieldnames = reader.fieldnames or []
        if "created" not in fieldnames:
            fieldnames.append("created")
        for row in reader:
            pkg = (row.get("pkg") or "").strip()
            if not pkg:
                continue
            created_val = (row.get("created") or "").strip()
            if not created_val and pkg in created_map:
                created_val = created_map[pkg]
                row["created"] = created_val

            apps.append({
                "id": (row.get("id") or "").strip(),
                "pkg": pkg,
                "name": (row.get("name") or "").strip(),
                "votes": _parse_int(row.get("votes"), 0),
                "created": _parse_created(created_val),
                "is_flutter": _parse_bool(row.get("is_flutter")),
                "is_react_native": _parse_bool(row.get("is_react_native")),
                "pairip_level": (row.get("pairip_level") or "NONE").strip(),
                "status": (row.get("status") or "").strip(),
                "source": (row.get("source") or "").strip(),
                "icon": (row.get("icon") or "").strip(),
            })
            updated_rows.append(row)

    try:
        with open(csv_path, mode="w", newline="", encoding="utf-8") as f:
            writer = csv.DictWriter(f, fieldnames=fieldnames)
            writer.writeheader()
            writer.writerows(updated_rows)
    except Exception:
        pass

    apps.sort(key=lambda x: (-x["votes"], x["name"].lower()))
    return apps


def compute_summary(apps):
    """Compute category counts matching the scanner's reporting logic."""
    return {
        "total": len(apps),
        "pure_clean": sum(1 for a in apps if a["status"] == "CLEAN"),
        "pairip_low": sum(1 for a in apps if a["status"] == "CLEAN_PAIRIP_LOW"),
        "pairip_medium": sum(1 for a in apps if a["status"] == "CLEAN_PAIRIP_MEDIUM" or a["pairip_level"] == "MEDIUM"),
        "react_native": sum(
            1 for a in apps
            if a["is_react_native"] and a["status"] in ("CLEAN", "CLEAN_PAIRIP_LOW", "CLEAN_PAIRIP_MEDIUM")
        ),
        "flutter": sum(1 for a in apps if a["is_flutter"]),
        "pairip_high": sum(1 for a in apps if a["pairip_level"] == "HIGH"),
        "not_found": sum(1 for a in apps if a["status"] == "NOT_FOUND"),
    }


def compute_diff(prev_snapshot, current_apps):
    """Compute added, removed, vote_changes, and status_changes against prev_snapshot."""
    curr_map = {a["pkg"]: a for a in current_apps}

    added = []
    for pkg, app in curr_map.items():
        if pkg not in prev_snapshot:
            added.append({
                "pkg": pkg,
                "name": app["name"],
                "votes": app["votes"],
                "status": app["status"],
            })
    added.sort(key=lambda x: -x["votes"])

    removed = []
    for pkg, prev in prev_snapshot.items():
        if pkg not in curr_map:
            removed.append({
                "pkg": pkg,
                "name": prev.get("name", ""),
                "votes": prev.get("votes", 0),
                "status": prev.get("status", ""),
            })
    removed.sort(key=lambda x: -x["votes"])

    vote_changes = []
    status_changes = []
    for pkg, app in curr_map.items():
        if pkg not in prev_snapshot:
            continue
        prev = prev_snapshot[pkg]
        old_votes = _parse_int(prev.get("votes"), 0)
        new_votes = app["votes"]
        if old_votes != new_votes:
            vote_changes.append({
                "pkg": pkg,
                "name": app["name"],
                "old_votes": old_votes,
                "new_votes": new_votes,
                "delta": new_votes - old_votes,
            })

        old_status = prev.get("status", "")
        new_status = app["status"]
        old_pairip = prev.get("pairip_level", "NONE")
        new_pairip = app["pairip_level"]
        if old_status != new_status or old_pairip != new_pairip:
            status_changes.append({
                "pkg": pkg,
                "name": app["name"],
                "old_status": old_status,
                "new_status": new_status,
                "old_pairip": old_pairip,
                "new_pairip": new_pairip,
            })

    vote_changes.sort(key=lambda x: (-abs(x["delta"]), -x["new_votes"]))
    status_changes.sort(key=lambda x: x["name"].lower())

    return {
        "added": added,
        "removed": removed,
        "vote_changes": vote_changes,
        "status_changes": status_changes,
    }


def _make_snapshot(apps):
    return {
        a["pkg"]: {
            "name": a["name"],
            "votes": a["votes"],
            "status": a["status"],
            "pairip_level": a["pairip_level"],
        }
        for a in apps
    }


def export_dashboard_data(csv_path="report.csv", docs_dir="docs"):
    """Generate docs/apps.json and docs/history.json from report.csv."""
    os.makedirs(docs_dir, exist_ok=True)
    now = datetime.now(timezone.utc)
    today_str = now.strftime("%Y-%m-%d")
    updated_at = now.strftime("%Y-%m-%dT%H:%M:%SZ")

    apps = load_apps_from_csv(csv_path)
    summary = compute_summary(apps)

    apps_payload = {
        "updated_at": updated_at,
        "total": len(apps),
        "summary": summary,
        "apps": [dict(a, updated_at=updated_at) for a in apps],
    }

    apps_path = os.path.join(docs_dir, "apps.json")
    with open(apps_path, mode="w", encoding="utf-8") as f:
        json.dump(apps_payload, f, ensure_ascii=False, separators=(",", ":"))

    history_path = os.path.join(docs_dir, "history.json")
    history = {"days": {}, "latest_date": None, "last_snapshot": {}, "prev_snapshot": {}, "snapshots": {}}
    if os.path.exists(history_path):
        try:
            with open(history_path, mode="r", encoding="utf-8") as f:
                loaded = json.load(f)
                if isinstance(loaded, dict):
                    history.update(loaded)
        except (json.JSONDecodeError, OSError):
            pass

    days = history.get("days") or {}
    latest_date = history.get("latest_date")
    last_snapshot = history.get("last_snapshot") or {}
    prev_snapshot = history.get("prev_snapshot") or {}
    snapshots = history.get("snapshots") or {}

    curr_snapshot = _make_snapshot(apps)

    # Backfill snapshots map if migrating from older format
    if not snapshots:
        if latest_date and last_snapshot:
            snapshots[latest_date] = last_snapshot
        prior_dates = sorted([d for d in days.keys() if d != latest_date])
        if prior_dates and prev_snapshot:
            snapshots[prior_dates[-1]] = prev_snapshot

    # Determine base snapshot to compute diff against for today's run
    prior_dates = sorted([d for d in snapshots.keys() if d < today_str])
    if prior_dates:
        base_date = prior_dates[-1]
        base_snapshot = snapshots[base_date]
    elif last_snapshot and latest_date and latest_date != today_str:
        base_snapshot = last_snapshot
    elif prev_snapshot:
        base_snapshot = prev_snapshot
    else:
        base_snapshot = {}

    diff = compute_diff(base_snapshot, apps)

    # Save today's snapshot permanently in history
    snapshots[today_str] = curr_snapshot

    days[today_str] = {
        "date": today_str,
        "updated_at": updated_at,
        "summary": summary,
        "diff": diff,
    }

    history_payload = {
        "latest_date": today_str,
        "days": dict(sorted(days.items())),
        "snapshots": dict(sorted(snapshots.items())),
        "last_snapshot": curr_snapshot,
        "prev_snapshot": base_snapshot,
    }

    with open(history_path, mode="w", encoding="utf-8") as f:
        json.dump(history_payload, f, ensure_ascii=False, separators=(",", ":"))

    return apps_payload, history_payload


if __name__ == "__main__":
    apps_data, hist_data = export_dashboard_data()
    print(f"Exported {apps_data['total']} apps and {len(hist_data['days'])} history day(s) to docs/")
