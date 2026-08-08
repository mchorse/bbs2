#!/usr/bin/env python3
"""Manage BBS UI language strings in UIKeys.java and string JSON files.

Usage:
    python py/lang.py add FIELD_NAME field.key "English" "Русский"
    python py/lang.py remove FIELD_NAME1 FIELD_NAME2...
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
FIELD_NAME_RE = re.compile(r"[A-Za-z_][A-Za-z0-9_]*")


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


def java_unescape(value: str) -> str:
    out: list[str] = []
    i = 0
    while i < len(value):
        ch = value[i]
        if ch == "\\" and i + 1 < len(value):
            nxt = value[i + 1]
            if nxt == "\\":
                out.append("\\")
            elif nxt == '"':
                out.append('"')
            elif nxt == "n":
                out.append("\n")
            elif nxt == "r":
                out.append("\r")
            elif nxt == "t":
                out.append("\t")
            else:
                out.append(nxt)
            i += 2
            continue
        out.append(ch)
        i += 1
    return "".join(out)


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


def read_uikeys_fields() -> tuple[str, dict[str, str], int, int]:
    text = UIKEYS_PATH.read_text(encoding="utf-8")
    block_start, end_start, end_end = find_field_region(text)
    fields = parse_fields(text[block_start:end_start])
    return text, fields, block_start, end_end


def write_uikeys_fields(text: str, fields: dict[str, str], block_start: int, end_end: int) -> None:
    lines = [format_field_line(name, fields[name]) for name in sorted(fields)]
    new_block = "\n" + "\n".join(lines) + "\n"
    new_text = text[:block_start] + new_block + "    /* @END */" + text[end_end:]
    UIKEYS_PATH.write_text(with_native_newlines(text, new_text), encoding="utf-8", newline="")


def lang_key_from_rhs(field_name: str, rhs: str) -> str:
    l10n = L10N_RE.match(rhs)
    if l10n is None:
        die(f"field {field_name} is not an L10n.lang(...) entry: {rhs}")
    return java_unescape(l10n.group(1))


def string_json_paths() -> list[Path]:
    if not STRINGS_DIR.is_dir():
        die(f"missing strings directory: {STRINGS_DIR}")
    paths = sorted(STRINGS_DIR.glob("*.json"))
    if not paths:
        die(f"no .json language files in {STRINGS_DIR}")
    return paths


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


def validate_field_name(field_name: str) -> None:
    if not FIELD_NAME_RE.fullmatch(field_name):
        die(f"invalid Java field name: {field_name}")


def validate_lang_key(lang_key: str) -> None:
    if not lang_key:
        die("language key must not be empty")
    if any(ch in lang_key for ch in '\r\n"'):
        die("language key must not contain quotes or newlines")


def cmd_add(field_name: str, lang_key: str, english: str, russian: str) -> int:
    validate_field_name(field_name)
    validate_lang_key(lang_key)

    for path in (UIKEYS_PATH, EN_PATH, RU_PATH):
        if not path.is_file():
            die(f"missing file: {path}")

    text, fields, block_start, end_end = read_uikeys_fields()
    new_rhs = f'L10n.lang("{java_escape(lang_key)}")'

    if field_name in fields:
        existing = fields[field_name]
        existing_key = lang_key_from_rhs(field_name, existing)
        if existing_key != lang_key:
            die(
                f"field {field_name} already exists with different key "
                f'"{existing_key}" (requested "{lang_key}")'
            )
        java_action = "unchanged"
    else:
        fields[field_name] = new_rhs
        java_action = "added"

    write_uikeys_fields(text, fields, block_start, end_end)

    en = load_json(EN_PATH)
    ru = load_json(RU_PATH)
    en_action = "updated" if lang_key in en else "added"
    ru_action = "updated" if lang_key in ru else "added"
    en[lang_key] = english
    ru[lang_key] = russian
    write_json(EN_PATH, en)
    write_json(RU_PATH, ru)

    print(f"UIKeys.java:  {field_name} ({java_action})")
    print(f"en_us.json:   {lang_key} ({en_action})")
    print(f"ru_ru.json:   {lang_key} ({ru_action})")
    return 0


def cmd_remove(field_names: list[str]) -> int:
    if not field_names:
        die("remove requires at least one FIELD_NAME")

    for name in field_names:
        validate_field_name(name)

    if not UIKEYS_PATH.is_file():
        die(f"missing file: {UIKEYS_PATH}")

    text, fields, block_start, end_end = read_uikeys_fields()
    missing = [name for name in field_names if name not in fields]
    if missing:
        die("unknown UIKeys field(s): " + ", ".join(missing))

    # Preserve first-seen order of field args for reporting; keys may collide if two fields share one.
    removed: list[tuple[str, str]] = []
    lang_keys: list[str] = []
    for name in field_names:
        if name not in fields:
            continue
        lang_key = lang_key_from_rhs(name, fields[name])
        removed.append((name, lang_key))
        if lang_key not in lang_keys:
            lang_keys.append(lang_key)
        del fields[name]

    write_uikeys_fields(text, fields, block_start, end_end)

    json_paths = string_json_paths()
    json_actions: dict[str, list[str]] = {}

    for path in json_paths:
        data = load_json(path)
        actions: list[str] = []
        for lang_key in lang_keys:
            if lang_key in data:
                del data[lang_key]
                actions.append(f"{lang_key} (removed)")
            else:
                actions.append(f"{lang_key} (missing)")
        write_json(path, data)
        json_actions[path.name] = actions

    for field_name, lang_key in removed:
        print(f"UIKeys.java:  {field_name} -> {lang_key} (removed)")

    for name in sorted(json_actions):
        for line in json_actions[name]:
            print(f"{name}:   {line}")

    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Manage UI language strings in UIKeys.java and en_us/ru_ru JSON."
    )
    sub = parser.add_subparsers(dest="command", required=True)

    add_parser = sub.add_parser("add", help="Add or update a language field and strings")
    add_parser.add_argument("field_name", help="Java field name, e.g. LANGUAGE_STRING")
    add_parser.add_argument("lang_key", help='Lang key, e.g. bbs.ui.language.string')
    add_parser.add_argument("english", help="English string for en_us.json")
    add_parser.add_argument("russian", help="Russian string for ru_ru.json")

    remove_parser = sub.add_parser("remove", help="Remove one or more language fields and strings")
    remove_parser.add_argument(
        "field_names",
        nargs="+",
        metavar="FIELD_NAME",
        help="One or more Java field names to remove",
    )

    args = parser.parse_args(argv)

    if args.command == "add":
        return cmd_add(args.field_name, args.lang_key, args.english, args.russian)
    if args.command == "remove":
        return cmd_remove(args.field_names)

    die(f"unknown command: {args.command}")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
