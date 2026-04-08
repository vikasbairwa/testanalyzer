#!/usr/bin/env python3
"""
Generate a large JaCoCo XML file for stress testing.

Default behavior:
- Reads a sample jacoco.xml
- Duplicates <package> blocks (or <class> blocks as fallback) 200 times
- Writes stress-test/large_jacoco.xml
- If still too small, continues duplicating until at least 20 MB
"""

from __future__ import annotations

import argparse
import copy
import os
import sys
import xml.etree.ElementTree as ET


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Bloat a JaCoCo XML for stress tests.")
    parser.add_argument(
        "--input",
        default=os.path.join(os.path.dirname(__file__), "sample_jacoco.xml"),
        help="Path to sample jacoco.xml (default: stress-test/sample_jacoco.xml)",
    )
    parser.add_argument(
        "--output",
        default=os.path.join(os.path.dirname(__file__), "large_jacoco.xml"),
        help="Output path for generated large XML (default: stress-test/large_jacoco.xml)",
    )
    parser.add_argument(
        "--multiplier",
        type=int,
        default=200,
        help="How many times to duplicate package/class nodes (default: 200)",
    )
    parser.add_argument(
        "--min-mb",
        type=int,
        default=20,
        help="Minimum target file size in MB; script keeps duplicating until reached (default: 20)",
    )
    return parser.parse_args()


def require_file(path: str) -> None:
    if not os.path.isfile(path):
        print(f"ERROR: Input file not found: {path}", file=sys.stderr)
        print("Tip: place a sample JaCoCo file at stress-test/sample_jacoco.xml", file=sys.stderr)
        sys.exit(1)


def duplicate_packages(root: ET.Element, multiplier: int) -> int:
    packages = root.findall("package")
    if not packages:
        return 0
    for _ in range(multiplier):
        for pkg in packages:
            root.append(copy.deepcopy(pkg))
    return len(packages)


def duplicate_classes(root: ET.Element, multiplier: int) -> int:
    classes = root.findall(".//class")
    if not classes:
        return 0
    # Append duplicated classes to first package when available.
    package = root.find("package")
    if package is None:
        # Fallback: append to root if package not present.
        target = root
    else:
        target = package
    for _ in range(multiplier):
        for cls in classes:
            target.append(copy.deepcopy(cls))
    return len(classes)


def write_xml(tree: ET.ElementTree, output_path: str) -> int:
    os.makedirs(os.path.dirname(output_path), exist_ok=True)
    tree.write(output_path, encoding="utf-8", xml_declaration=True)
    return os.path.getsize(output_path)


def main() -> None:
    args = parse_args()
    require_file(args.input)

    tree = ET.parse(args.input)
    root = tree.getroot()

    # Prefer package duplication (JaCoCo standard), fallback to class duplication.
    duplicated_count = duplicate_packages(root, args.multiplier)
    mode = "package"
    if duplicated_count == 0:
        duplicated_count = duplicate_classes(root, args.multiplier)
        mode = "class"

    if duplicated_count == 0:
        print("ERROR: Could not find <package> or <class> nodes to duplicate.", file=sys.stderr)
        sys.exit(1)

    size_bytes = write_xml(tree, args.output)
    min_size_bytes = args.min_mb * 1024 * 1024

    # If source file is tiny, keep expanding until minimum size target is reached.
    while size_bytes < min_size_bytes:
        if mode == "package":
            duplicate_packages(root, 1)
        else:
            duplicate_classes(root, 1)
        size_bytes = write_xml(tree, args.output)

    size_mb = size_bytes / (1024 * 1024)
    print(f"Input file   : {args.input}")
    print(f"Output file  : {args.output}")
    print(f"Mode         : duplicated <{mode}> nodes")
    print(f"Multiplier   : {args.multiplier} (+auto growth to min size)")
    print(f"Final size   : {size_mb:.2f} MB")
    print("Generated large_jacoco.xml successfully.")


if __name__ == "__main__":
    main()
