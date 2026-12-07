#!/usr/bin/env python3
"""Builds compact icon pack JSON files for the app from the official npm packages.

Usage: build_icon_packs.py <phosphor_pkg_dir> <fontawesome_pkg_dir> <out_dir>

  <phosphor_pkg_dir>   extracted @phosphor-icons/core  (contains assets/<weight>/*.svg)
  <fontawesome_pkg_dir> extracted @fortawesome/fontawesome-free (contains svgs/<style>/*.svg)

Output files (read by the app from assets/icons/):
  phosphor.json, fontawesome.json   ->   [["name","style",w,h,"path-data"], ...]
"""
import glob
import json
import os
import re
import sys


def num(v):
    return int(v) if float(v).is_integer() else round(float(v), 3)


def parse_svg(path):
    s = open(path, encoding="utf-8").read()
    m = re.search(r'viewBox="([^"]+)"', s)
    if not m:
        return None
    vb = [float(x) for x in re.split(r"[\s,]+", m.group(1).strip())]
    if len(vb) != 4:
        return None
    ds = re.findall(r'<path\b[^>]*?\sd="([^"]+)"', s)
    if not ds:
        return None
    d = " ".join(re.sub(r"\s+", " ", x).strip() for x in ds)
    return num(vb[2]), num(vb[3]), d


def build_phosphor(root, keep=("regular", "bold", "fill")):
    out = []
    for weight in keep:
        for f in sorted(glob.glob(os.path.join(root, "assets", weight, "*.svg"))):
            name = os.path.basename(f)[:-4]
            if weight != "regular" and name.endswith("-" + weight):
                name = name[: -(len(weight) + 1)]
            r = parse_svg(f)
            if r:
                out.append([name, weight, r[0], r[1], r[2]])
    return out


def build_fa(root, keep=("solid", "regular", "brands")):
    out = []
    for style in keep:
        for f in sorted(glob.glob(os.path.join(root, "svgs", style, "*.svg"))):
            name = os.path.basename(f)[:-4]
            r = parse_svg(f)
            if r:
                out.append([name, style, r[0], r[1], r[2]])
    return out


def main():
    if len(sys.argv) != 4:
        print(__doc__)
        return 2
    ph, fa, out = sys.argv[1:4]
    os.makedirs(out, exist_ok=True)
    for fname, items in (("phosphor.json", build_phosphor(ph)), ("fontawesome.json", build_fa(fa))):
        with open(os.path.join(out, fname), "w", encoding="utf-8") as fh:
            json.dump(items, fh, separators=(",", ":"))
        print(f"{fname}: {len(items)} icons")
        if not items:
            print(f"::warning::{fname} is empty - check the package layout")
    return 0


if __name__ == "__main__":
    sys.exit(main())
