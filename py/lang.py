#!/usr/bin/env python3
"""Insert a BBS UI language string into UIKeys.java and en/ru string JSON files.

Usage:
    python py/lang.py "FIELD_NAME" "bbs.ui.language.key" "English" "Russian"
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
UIKEYS_PATH = ROOT / "src" / "client" / "java" / "mchorse" / "bbs_mod" / "ui" / "UIKeys.java"
STRINGS_DIR = ROOT / "src" / "client" / "resources" / "assets" / "bbs" / "assets" / "strings"
EN_PATH = STRINGS_DIR / "en_us.json"
RU_PATH = STRINGS_DIR / "ru_ru.json"

FIELD_RE = re.compile(
    r"^\s*public static final IKey ([A-Za-z_][A-Za-z0-9_]*) = (.+);\s*$"
)
L10N_RE = re.compile(r'^L10n\.lang\(\s*"((?:\\.|[^"\\])*)"\s*\)$')
START_RE = re.compile(r"(?m)^[ \t]*/\* @START \*/\s*$")
END_RE = re.compile(r"(?m)^[ \t]*/\* @END \*/\s*$")


def die(message: str) -> None:
    print(f"error: {message}", file=sys.stderr)
    raise SystemExit(1)


def java_escape(value: str) -> str:
    return (
        value.replace("\\", "\\\\")
        .replace('"', '\\"')
        .replace("\r", "\\r")
        .replace("\n", "\\n")
        .replace("\t", "\\t")
    )


def format_field_line(name: str, rhs: str) -> str:
    return f"    public static final IKey {name} = {rhs};"


def parse_fields(block: str) -> dict[str, str]:
    """Map field name -> right-hand side expression (without trailing semicolon)."""
    fields: dict[str, str] = {}
    for line in block.splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith("/*"):
            continue
        match = FIELD_RE.match(line)
        if not match:
            die(f"unrecognized line in UIKeys field list: {line.rstrip()}")
        name, rhs = match.group(1), match.group(2).strip()
        if name in fields:
            die(f"duplicate field in UIKeys.java: {name}")
        fields[name] = rhs
    return fields


def find_field_region(text: str) -> tuple[int, int, int]:
    """Return (after_start_mark, end_mark_start, end_mark_end)."""
    start_match = START_RE.search(text)
    end_match = END_RE.search(text)
    if start_match is None or end_match is None or end_match.start() < start_match.end():
        die(f"could not find /* @START */ / /* @END */ markers in {UIKEYS_PATH}")
    return start_match.end(), end_match.start(), end_match.end()


def with_native_newlines(original: str, text: str) -> str:
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    if "\r\n" in original:
        return text.replace("\n", "\r\n")
    return text


def update_uikeys(field_name: str, lang_key: str) -> str:
    text = UIKEYS_PATH.read_text(encoding="utf-8")
    block_start, end_start, _end_end = find_field_region(text)
    block = text[block_start:end_start]
    fields = parse_fields(block)

    new_rhs = f'L10n.lang("{java_escape(lang_key)}")'
    if field_name in fields:
        existing = fields[field_name]
        l10n = L10N_RE.match(existing)
        if l10n is None:
            die(
                f"field {field_name} already exists but is not an L10n.lang(...) entry: {existing}"
            )
        if l10n.group(1) != lang_key:
            die(
                f"field {field_name} already exists with different key "
                f'"{l10n.group(1)}" (requested "{lang_key}")'
            )
        action = "unchanged"
    else:
        fields[field_name] = new_rhs
        action = "added"

    lines = [format_field_line(name, fields[name]) for name in sorted(fields)]
    new_block = "\n" + "\n".join(lines) + "\n"
    # Always rewrite the end marker at the standard 4-space indent.
    new_text = text[:block_start] + new_block + "    /* @END */" + text[_end_end:]
    UIKEYS_PATH.write_text(with_native_newlines(text, new_text), encoding="utf-8", newline="")
    return action


def load_json(path: Path) -> dict[str, str]:
    if not path.is_file():
        die(f"missing JSON file: {path}")
    data = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(data, dict):
        die(f"expected JSON object in {path}")
    return data


def write_json(path: Path, data: dict[str, str]) -> None:
    ordered = {key: data[key] for key in sorted(data)}
    text = json.dumps(ordered, ensure_ascii=False, indent="\t")
    text = text.replace("\n", "\r\n") + "\r\n"
    path.write_bytes(text.encode("utf-8"))


def update_strings(lang_key: str, english: str, russian: str) -> tuple[str, str]:
    en = load_json(EN_PATH)
    ru = load_json(RU_PATH)

    en_action = "updated" if lang_key in en else "added"
    ru_action = "updated" if lang_key in ru else "added"
    en[lang_key] = english
    ru[lang_key] = russian

    write_json(EN_PATH, en)
    write_json(RU_PATH, ru)
    return en_action, ru_action


def validate_args(field_name: str, lang_key: str) -> None:
    if not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", field_name):
        die(f"invalid Java field name: {field_name}")
    if not lang_key:
        die("language key must not be empty")
    if any(ch in lang_key for ch in '\r\n"'):
        die("language key must not contain quotes or newlines")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Insert a UI language string into UIKeys.java and en_us/ru_ru JSON."
    )
    parser.add_argument("field_name", help="Java field name, e.g. LANGUAGE_STRING")
    parser.add_argument("lang_key", help='Lang key, e.g. bbs.ui.language.string')
    parser.add_argument("english", help="English string for en_us.json")
    parser.add_argument("russian", help="Russian string for ru_ru.json")
    args = parser.parse_args(argv)

    validate_args(args.field_name, args.lang_key)

    for path in (UIKEYS_PATH, EN_PATH, RU_PATH):
        if not path.is_file():
            die(f"missing file: {path}")

    java_action = update_uikeys(args.field_name, args.lang_key)
    en_action, ru_action = update_strings(args.lang_key, args.english, args.russian)

    print(f"UIKeys.java:  {args.field_name} ({java_action})")
    print(f"en_us.json:   {args.lang_key} ({en_action})")
    print(f"ru_ru.json:   {args.lang_key} ({ru_action})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
