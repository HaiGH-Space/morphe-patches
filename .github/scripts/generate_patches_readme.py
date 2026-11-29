#!/usr/bin/env python3
"""
Generates the patches section of README.md from patches-list.json
and injects it between <!-- PATCHES_START --> / <!-- PATCHES_END --> markers.

The README section is a compact one-row-per-app index table. The full
per-patch details are written to PATCHES.md, where each app gets its own
`## App (package)` heading so anchors are unique and deep links work.

python3 generate_patches_readme.py <owner/repo> <branch> [patches-list.json] [README.md] [PATCHES.md]
"""

import json
import re
import sys
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from html import escape, unescape
from pathlib import Path

#
# Add the Play Store app icons to the generated README and PATCHES.md.
# Set this to true if you want to display app icons in your readme patches list.
#
INCLUDE_APP_ICONS = False

#
# Icons to use instead of the Play Store icon, keyed by package name.
# Add an icon here for apps that have no icon, such as apps not on the Play Store,
# or to replace an icon. The icon can be a URL, or a path relative to README.md
# and PATCHES.md such as ".github/assets/my-app-icon.svg".
# The "universal" entry is the icon of the universal patches.
#
ICON_OVERRIDES = {
    "universal": ".github/assets/universal-icon.svg",
    # "com.example.app": "https://example.com/icon.png",
}


if len(sys.argv) < 3:
    print("Usage: generate_patches_readme.py <owner/repo> <branch> [json] [README] [PATCHES]")
    sys.exit(1)

repo_full = sys.argv[1]
branch = sys.argv[2]
json_path = Path(sys.argv[3]) if len(sys.argv) > 3 else Path("patches-list.json")
readme_path = Path(sys.argv[4]) if len(sys.argv) > 4 else Path("README.md")
patches_path = Path(sys.argv[5]) if len(sys.argv) > 5 else Path("PATCHES.md")

if "/" not in repo_full:
    raise ValueError(f"Invalid repo format: {repo_full} (expected owner/repo)")

owner, repo = repo_full.split("/", 1)

# Redirects /<package name> to the Play Store icon of the app, a 404 if the Play Store does not have it.
PLAY_STORE_ICON_URL = "https://publicmetadata.co.uk"

# Icon of apps the Play Store does not have. Relative to README.md and PATCHES.md.
BLANK_ICON_PATH = ".github/assets/blank-app-icon.svg"

with open(json_path, encoding="utf-8") as f:
    data = json.load(f)


# Group patches by package; patches with no compatiblePackages are universal.
# JSON structure: compatiblePackages is a list of objects with
# { packageName, name, targets: [{ version, isExperimental, description }] }
by_pkg = {}  # packageName -> { name, patches, targets }
universal = {}

for patch in data["patches"]:
    compatible_packages = patch.get("compatiblePackages")
    if not compatible_packages:
        # Deduplicate universal patches by name.
        if patch["name"] not in universal:
            universal[patch["name"]] = patch
        continue

    for pkg_entry in compatible_packages:
        package_name = pkg_entry["packageName"]
        app_name = pkg_entry.get("name") or package_name
        if package_name not in by_pkg:
            by_pkg[package_name] = {
                "name": app_name,
                "patches": {},
                "targets": pkg_entry.get("targets", []),
            }

        # Deduplicate patches that appear across multiple packages.
        if patch["name"] not in by_pkg[package_name]["patches"]:
            by_pkg[package_name]["patches"][patch["name"]] = patch


def anchor(name):
    """Convert a heading to a GitHub-compatible anchor slug (github-slugger rules).

    Spaces become hyphens, then all non-word characters (dots, parens, slashes,
    etc.) are removed, so `## 1.1.1.1 (com.foo.bar)` anchors as `#1111-comfoobar`.
    """
    slug = re.sub(r"\s+", "-", name.lower())
    slug = re.sub(r"[^\w\-]+", "", slug)
    slug = re.sub(r"-+", "-", slug)
    return slug.strip("-")


def play_store_link(package_name):
    """Generate Google Play Store URL from package name."""
    return f"https://play.google.com/store/apps/details?id={package_name}"


def app_icon(package_name, size):
    """Icon of the app, the "universal" override for the universal patches (no package
    name), or an empty string if icons are off or there is no icon.

    The alt text is empty because the app name is always next to the icon.
    """
    if not INCLUDE_APP_ICONS:
        return ""
    src = icons.get(package_name) if package_name else ICON_OVERRIDES.get("universal")
    if not src:
        return ""
    return f'<img src="{escape(src)}" width="{size}" height="{size}" alt="">'


class _NoRedirectHandler(urllib.request.HTTPRedirectHandler):
    """Makes a redirect raise an HTTPError instead of being followed."""

    def redirect_request(self, *args, **kwargs):
        return None


_no_redirect_opener = urllib.request.build_opener(_NoRedirectHandler)


def icon_api_status(url):
    """HTTP status of the icon API for a URL, or None if the request failed."""
    # Cloudflare rejects the default Python user agent with a 403.
    request = urllib.request.Request(
        url, method="HEAD", headers={"User-Agent": "patches-readme-generator"}
    )
    try:
        with _no_redirect_opener.open(request, timeout=15) as response:
            return response.status
    except urllib.error.HTTPError as ex:
        # Redirects and error responses are raised, the status is the result.
        return ex.code
    except OSError as ex:
        # Network failures, including timeouts.
        sys.stderr.write(f"Icon lookup failed for {url}: {ex}\n")
        return None


def existing_icons(readme_text):
    """Icon of each package in the README index table, keyed by package name."""
    found = {}
    for line in readme_text.splitlines():
        img = re.search(r'<img src="([^"]*)"', line)
        package = re.search(r"\[`([^`]+)`\]\(https://play\.google\.com/", line)
        if img and package:
            found[unescape(package.group(1))] = unescape(img.group(1))
    return found


def resolve_icon(package_name, existing):
    """Icon of an app, or None if it could not be looked up.

    An icon in ICON_OVERRIDES is always used. Otherwise an icon already in the README
    is kept without a lookup: a verified icon, an icon added by hand, or the blank
    icon of an app the icon API does not have. Only apps without an icon are looked
    up, and None leaves the app without an icon so the next run looks it up again.
    """
    override = ICON_OVERRIDES.get(package_name)
    if override:
        return override

    current = existing.get(package_name)
    if current:
        return current

    api_url = f"{PLAY_STORE_ICON_URL}/{package_name}"
    status = icon_api_status(api_url)
    if status is not None and 300 <= status < 400:
        print(f"Found icon for {package_name}")
        return api_url
    if status == 404:
        print(f"No icon for {package_name}, using the blank icon")
        return BLANK_ICON_PATH

    # Other statuses, such as a Cloudflare 403 or a server error, may be temporary.
    sys.stderr.write(f"Icon lookup failed for {package_name} (HTTP {status}), will retry next run\n")
    return None


def resolve_icons(package_names, existing):
    """Icon of each package, missing icons looked up in parallel."""
    with ThreadPoolExecutor(max_workers=8) as executor:
        resolved = executor.map(lambda name: resolve_icon(name, existing), package_names)
        return dict(zip(package_names, resolved))


def app_anchor(app_name, package_name):
    """Unique anchor for an app section heading: `## Name (package)`."""
    return anchor(f"{app_name} ({package_name})")


def version_labels(targets):
    """Supported version labels for a package, experimental ones flagged."""
    labels = []
    for target in targets:
        version = target.get("version")
        if version is None:
            continue
        label = f"experimental {version}" if target.get("isExperimental") else version
        labels.append(label)
    return labels


def clean_description(text):
    """Collapse all whitespace in a description into single spaces."""
    return re.sub(r"\s+", " ", (text or "")).strip()


def markdown_cell(text):
    """Escape HTML and markdown table syntax for use inside a table cell."""
    text = escape(text, quote=False)
    return text.replace("|", "\\|").replace("\n", "<br>")


def options_summary(options, visible=3):
    """Render a compact options summary for a table details cell."""
    titles = [opt.get("title") or opt.get("key") for opt in options or []]
    titles = [title for title in titles if title]
    if not titles:
        return ""

    shown = titles[:visible]
    remaining = len(titles) - len(shown)
    summary = ", ".join(escape(title, quote=False) for title in shown)
    if remaining > 0:
        summary += f", +{remaining} more"
    return f"<br><sub>Options: {summary}</sub>"


def patches_table(patches):
    """Render a sorted markdown table of patches with full descriptions."""
    rows = [
        "| Patch | Details |",
        "|---|---|",
    ]

    for patch in sorted(patches, key=lambda p: p["name"]):
        description = clean_description(patch.get("description") or "")
        details = markdown_cell(description) + options_summary(patch.get("options") or [])
        rows.append(f"| **{escape(patch['name'], quote=False)}** | {details} |")

    return "\n".join(rows)


def versions_line(targets):
    """Render supported versions as compact inline code badges."""
    labels = version_labels(targets)
    if not labels:
        return ""
    return "**Supported versions:** " + " ".join(f"`{escape(label)}`" for label in labels)


def index_row(index, app_name, package_name, count, labels):
    """One row of the compact README index table."""
    app_cell = f"[**{escape(app_name, quote=False)}**](PATCHES.md#{app_anchor(app_name, package_name)})"
    icon = app_icon(package_name, 24)
    if icon:
        app_cell = f"{icon} {app_cell}"
    version_cell = ", ".join(f"`{escape(label)}`" for label in labels) if labels else "—"
    package_cell = (
        f"[`{escape(package_name, quote=False)}`]({play_store_link(package_name)})"
        if package_name
        else "—"
    )
    return f"| {index} | {app_cell} | {count} | {version_cell} | {package_cell} |"


def build_patches_showcase_svg():
    """Generate a dark-mode animated SVG showcase of supported apps."""
    cards = []
    for package_name, entry in sorted_packages:
        patches = list(entry["patches"].values())
        labels = version_labels(entry["targets"])
        ver_text = ", ".join(labels) if labels else "Any version"
        cards.append((entry["name"], package_name, len(patches), ver_text))

    if universal:
        cards.append(("Universal", "All packages", len(universal), "Any version"))

    width = 880
    pad_x = 24
    header_h = 64
    card_h = 84
    gap_x = 16
    gap_y = 14
    cols = 2
    card_w = (width - pad_x * 2 - gap_x) // cols
    rows = max(1, (len(cards) + cols - 1) // cols)
    height = header_h + rows * card_h + (rows - 1) * gap_y + 24

    svg_parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {height}" width="100%" role="img" aria-label="Supported Patches">',
        "  <defs>",
        '    <linearGradient id="bg-grad" x1="0" y1="0" x2="1" y2="1">',
        '      <stop offset="0%" stop-color="#0b1120"/>',
        '      <stop offset="100%" stop-color="#0f172a"/>',
        "    </linearGradient>",
        '    <linearGradient id="accent-line" x1="0" y1="0" x2="1" y2="0">',
        '      <stop offset="0%" stop-color="#2d5ba8"/>',
        '      <stop offset="50%" stop-color="#4da9a9"/>',
        '      <stop offset="100%" stop-color="#2d5ba8"/>',
        "    </linearGradient>",
        "  </defs>",
        f'  <rect width="{width}" height="{height}" rx="12" fill="url(#bg-grad)" stroke="#1e293b" stroke-width="1.5"/>',
        f'  <rect x="0" y="0" width="{width}" height="2" rx="1" fill="url(#accent-line)">',
        '    <animate attributeName="opacity" values="0.6;1;0.6" dur="3.5s" repeatCount="indefinite"/>',
        "  </rect>",
        # Header
        '  <circle cx="32" cy="34" r="4" fill="#4da9a9">',
        '    <animate attributeName="opacity" values="1;0.35;1" dur="2.2s" repeatCount="indefinite"/>',
        "  </circle>",
        '  <text x="46" y="39" fill="#e2e8f0" font-family="ui-sans-serif, system-ui, -apple-system, Segoe UI, Roboto, sans-serif" font-size="14" font-weight="700" letter-spacing="0.06em">SUPPORTED PATCHES</text>',
        f'  <text x="{width - 24}" y="39" text-anchor="end" fill="#94a3b8" font-family="ui-monospace, SFMono-Regular, Menlo, Consolas, monospace" font-size="12">v{escape(ver)} · {escape(branch)} · {total} patches · {len(sorted_packages)} apps</text>',
        f'  <line x1="24" y1="54" x2="{width - 24}" y2="54" stroke="#1e293b" stroke-width="1"/>',
    ]

    for idx, (app_name, pkg_name, count, ver_text) in enumerate(cards):
        col = idx % cols
        row = idx // cols
        x = pad_x + col * (card_w + gap_x)
        y = header_h + row * (card_h + gap_y)
        patch_label = f"{count} patch" if count == 1 else f"{count} patches"

        svg_parts.extend([
            f'  <g transform="translate({x}, {y})">',
            f'    <rect width="{card_w}" height="{card_h}" rx="10" fill="#111a2e" stroke="#1e293b" stroke-width="1"/>',
            f'    <rect x="0" y="14" width="3" height="{card_h - 28}" rx="1.5" fill="#4da9a9"/>',
            f'    <text x="18" y="30" fill="#f1f5f9" font-family="ui-sans-serif, system-ui, -apple-system, Segoe UI, Roboto, sans-serif" font-size="15" font-weight="600">{escape(app_name)}</text>',
            f'    <text x="18" y="50" fill="#64748b" font-family="ui-monospace, SFMono-Regular, Menlo, Consolas, monospace" font-size="11.5">{escape(pkg_name)}</text>',
            f'    <text x="18" y="69" fill="#94a3b8" font-family="ui-monospace, SFMono-Regular, Menlo, Consolas, monospace" font-size="11">Target: {escape(ver_text)}</text>',
            f'    <rect x="{card_w - 102}" y="18" width="86" height="24" rx="12" fill="#172554" stroke="#2d5ba8" stroke-width="1"/>',
            f'    <text x="{card_w - 59}" y="34" text-anchor="middle" fill="#93c5fd" font-family="ui-sans-serif, system-ui, -apple-system, Segoe UI, Roboto, sans-serif" font-size="11.5" font-weight="600">{escape(patch_label)}</text>',
            "  </g>",
        ])

    svg_parts.append("</svg>")
    return "\n".join(svg_parts) + "\n"


def build_readme_section():
    """Build the compact SVG showcase block for the README."""
    return "\n".join([
        '<div align="center">',
        '  <a href="PATCHES.md">',
        '    <img src=".github/assets/patches-showcase.svg" width="100%" alt="Supported Patches" />',
        '  </a>',
        '  <br />',
        '  <sub><a href="PATCHES.md">View full patch details &amp; Play Store links &rarr;</a></sub>',
        '</div>',
    ])


def icon_lines(package_name):
    """Icon below an app section heading, or nothing if there is no icon.

    Not in the heading, which would change its anchor.
    """
    icon = app_icon(package_name, 48)
    return [icon, ""] if icon else []


def build_patches_doc():
    """Build the full PATCHES.md reference with one section per app."""
    sections = [
        "# Patches",
        "",
        f"> Generated from `patches-list.json` — **v{ver}** (`{branch}`) · "
        f"**{total} patches** across **{len(sorted_packages)} apps** · "
        f"back to [README](README.md)",
        "",
        "---",
        "",
    ]

    for package_name, entry in sorted_packages:
        patches = list(entry["patches"].values())
        sections.append(f"## {entry['name']} ({package_name})")
        sections.append("")
        sections.extend(icon_lines(package_name))

        versions = versions_line(entry["targets"])
        if versions:
            sections.append(versions)
            sections.append("")

        sections.append(patches_table(patches))
        sections.append("")
        sections.append("---")
        sections.append("")

    if universal:
        sections.append("## Universal")
        sections.append("")
        sections.extend(icon_lines(""))
        sections.append(patches_table(list(universal.values())))
        sections.append("")

    return "\n".join(sections).rstrip() + "\n"


# Build and inject.
raw_ver = data["version"]
ver = raw_ver.lstrip("v")
total = sum(len(entry["patches"]) for entry in by_pkg.values()) + len(universal)
sorted_packages = sorted(by_pkg.items(), key=lambda item: item[1]["name"].lower())

readme = readme_path.read_text(encoding="utf-8")

icons = (
    resolve_icons([package_name for package_name, _ in sorted_packages], existing_icons(readme))
    if INCLUDE_APP_ICONS
    else {}
)

# Marker pattern matches both <!-- PATCHES_START --> and <!-- PATCHES_START EXPANDED -->.
START_PATTERN = r"<!-- PATCHES_START(?:\s+EXPANDED)?\s*-->"
END_MARKER = "<!-- PATCHES_END -->"

marker_match = re.search(START_PATTERN, readme)

if not marker_match or END_MARKER not in readme:
    # Fallback: print to stdout so CI can catch the issue.
    print(build_readme_section())
    sys.stderr.write(
        f"Markers <!-- PATCHES_START [EXPANDED] --> / {END_MARKER} not found in {readme_path}. "
        "Printed to stdout instead.\n"
    )
    sys.exit(1)

actual_start = marker_match.group(0)

generated = build_readme_section()
new_readme = re.sub(
    rf"{START_PATTERN}.*?{re.escape(END_MARKER)}",
    f"{actual_start}\n{generated}\n{END_MARKER}",
    readme,
    flags=re.DOTALL,
)
showcase_path = readme_path.parent / ".github" / "assets" / "patches-showcase.svg"
showcase_path.parent.mkdir(parents=True, exist_ok=True)
showcase_path.write_text(build_patches_showcase_svg(), encoding="utf-8")

readme_path.write_text(new_readme, encoding="utf-8")
patches_path.write_text(build_patches_doc(), encoding="utf-8")
print(
    f"Injected patches section into {readme_path} and wrote {patches_path} "
    f"(v{ver}, branch={branch}, {total} patches, {len(sorted_packages)} apps)"
)