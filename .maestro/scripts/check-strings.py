#!/usr/bin/env python3
"""Checks that every text exists in both languages.

Usage: check-strings.py [shared] [android] [ios] [widget]   (default: all four)
"""
import re
import sys
import xml.etree.ElementTree as ElementTree
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PLACEHOLDER = re.compile(r"%\d+\$[a-z]")


def android_strings(path):
    if not path.exists():
        return None
    return {
        node.get("name"): node.text
        for node in ElementTree.parse(path).getroot().findall("string")
        if node.get("translatable") != "false"
    }


def ios_strings(path):
    if not path.exists():
        return None
    return dict(re.findall(r'^"(.+?)" = "(.*)";$', path.read_text(encoding="utf-8"), re.M))


def compare(folder, read, file_name, english, *chinese):
    texts = {name: read(ROOT / folder / name / file_name) for name in (english, *chinese)}
    errors = [f"{folder}/{name}/{file_name} is missing" for name, text in texts.items() if text is None]
    if errors:
        return errors

    if not texts[english]:
        errors.append(f"{folder}/{english}/{file_name} has no text")

    for name in chinese:
        for key in sorted(texts[english].keys() ^ texts[name].keys()):
            errors.append(f"{folder}: '{key}' is not in both {english} and {name}")
        for key in sorted(texts[english].keys() & texts[name].keys()):
            if sorted(PLACEHOLDER.findall(texts[english][key])) != sorted(PLACEHOLDER.findall(texts[name][key])):
                errors.append(f"{folder}: '{key}' has different placeholders in {english} and {name}")

    for name in chinese[1:]:
        if texts[name] != texts[chinese[0]]:
            errors.append(f"{folder}: {chinese[0]} and {name} differ")

    print(f"{folder}: {len(texts[english])} texts in {', '.join(texts)}")
    return errors


CHECKS = {
    "shared": lambda: compare(
        "shared/src/commonMain/composeResources", android_strings, "strings.xml", "values", "values-zh"
    ),
    "android": lambda: compare(
        "androidApp/src/main/res", android_strings, "strings.xml", "values", "values-zh-rTW", "values-zh"
    ),
    "ios": lambda: compare(
        "iosApp/iosApp", ios_strings, "InfoPlist.strings", "en.lproj", "zh-Hant.lproj", "zh-Hans.lproj"
    ),
    "widget": lambda: compare(
        "iosApp/MusicWidget", ios_strings, "Localizable.strings", "en.lproj", "zh-Hant.lproj", "zh-Hans.lproj"
    ),
}

problems = [error for name in sys.argv[1:] or CHECKS for error in CHECKS[name]()]
print("\n".join(problems) or "OK")
sys.exit(bool(problems))
