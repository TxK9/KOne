#!/usr/bin/env python3
"""Check Android string resources for translation drift.

For every locale directory under app/src/main/res this reports:
  * keys present in the default `values/` resources but missing from the locale,
  * keys present in the locale but absent from `values/` (stale translations),
  * format placeholders (`%1$s`, `%d`, ...) that differ between the default string
    and its translation,
  * names defined more than once in the same directory, which aapt2 rejects. This
    catches entries a merge appends to a second file of the same locale.

Plurals are compared per quantity against the default `other` item, because
locales legitimately use different quantity sets.

Locales listed in REQUIRED_COMPLETE must be complete; any missing key fails the
check. Other locales fall back to English and are reported only.

Usage: python3 config/translations/check_translations.py [path/to/res]
Exit status is non-zero when a required locale is incomplete, a stale key exists,
a placeholder mismatch is found in any locale, or a name is defined twice.
"""

import glob
import os
import re
import sys
import xml.etree.ElementTree as ET

REQUIRED_COMPLETE = ("values-zh-rCN", "values-zh-rTW")
LOCALE_DIR = re.compile(r"^values-(?:[a-z]{2,3}(?:-r[A-Z]{2})?|b\+[A-Za-z0-9+]+)$")
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfxXc]")


def text_of(element):
    return "".join(element.itertext())


def duplicates(directory):
    """Return "name (file, file)" for each resource name defined more than once."""
    seen = {}
    for path in sorted(glob.glob(os.path.join(directory, "*.xml"))):
        for element in ET.parse(path).getroot():
            if element.tag in ("string", "plurals", "string-array"):
                seen.setdefault(element.get("name"), []).append(os.path.basename(path))
    return [f"{name} ({', '.join(files)})" for name, files in sorted(seen.items()) if len(files) > 1]


def load(directory):
    """Return {name: list of texts} for translatable strings, plurals and arrays."""
    entries = {}
    for path in sorted(glob.glob(os.path.join(directory, "*.xml"))):
        root = ET.parse(path).getroot()
        for element in root:
            if element.tag not in ("string", "plurals", "string-array"):
                continue
            if element.get("translatable") == "false":
                continue
            name = element.get("name")
            if element.tag == "string":
                entries[name] = ("string", [text_of(element)])
            elif element.tag == "plurals":
                items = {item.get("quantity"): text_of(item) for item in element}
                entries[name] = ("plurals", items)
            else:
                entries[name] = ("string-array", [text_of(item) for item in element])
    return entries


def placeholders(text):
    return sorted(match.group(0) for match in PLACEHOLDER.finditer(text))


def compare_placeholders(name, base, translated):
    kind, base_value = base
    _, value = translated
    problems = []
    if kind == "string":
        if placeholders(base_value[0]) != placeholders(value[0]):
            problems.append(f"{name}: {placeholders(base_value[0])} != {placeholders(value[0])}")
    elif kind == "plurals":
        expected = placeholders(base_value.get("other", ""))
        for quantity, text in value.items():
            found = placeholders(text)
            # Quantities such as "one" or "zero" may omit the number entirely.
            if found != expected and not (quantity != "other" and not found):
                problems.append(f"{name}[{quantity}]: {expected} != {found}")
    else:
        for index, (a, b) in enumerate(zip(base_value, value)):
            if placeholders(a) != placeholders(b):
                problems.append(f"{name}[{index}]: {placeholders(a)} != {placeholders(b)}")
    return problems


def main():
    res = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        os.path.dirname(__file__), "..", "..", "app", "src", "main", "res"
    )
    res = os.path.normpath(res)
    base = load(os.path.join(res, "values"))
    failed = False
    for name in duplicates(os.path.join(res, "values")):
        print(f"values: duplicate: {name} [FAIL]")
        failed = True
    for directory in sorted(os.listdir(res)):
        if not LOCALE_DIR.match(directory):
            continue
        translated = load(os.path.join(res, directory))
        if not translated:
            continue
        missing = sorted(name for name in base if name not in translated)
        stale = sorted(name for name in translated if name not in base)
        mismatched = []
        for name, value in translated.items():
            if name in base and base[name][0] == value[0]:
                mismatched += compare_placeholders(name, base[name], value)
            elif name in base:
                mismatched.append(f"{name}: resource type {base[name][0]} != {value[0]}")
        duplicated = duplicates(os.path.join(res, directory))
        required = directory in REQUIRED_COMPLETE
        status = "ok"
        if (required and missing) or stale or mismatched or duplicated:
            status = "FAIL"
            failed = True
        print(f"{directory}: {len(missing)} missing, {len(stale)} stale, "
              f"{len(mismatched)} placeholder mismatches, {len(duplicated)} duplicates [{status}]")
        if required or stale or mismatched:
            for name in missing:
                print(f"  missing: {name}")
        for name in stale:
            print(f"  stale: {name}")
        for problem in mismatched:
            print(f"  placeholder: {problem}")
        for name in duplicated:
            print(f"  duplicate: {name}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
