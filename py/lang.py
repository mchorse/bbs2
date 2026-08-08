#!/usr/bin/env python3
"""Manage BBS UI language strings in UIKeys.java and string JSON files.

Usage:
    python py/lang.py add FIELD_NAME field.key "English" "Русский"
    python py/lang.py add --auto field.key "English" "Русский"
    python py/lang.py remove FIELD_NAME1 FIELD_NAME2...
    python py/lang.py rename OLD_FIELD [--field NEW_FIELD] [--key NEW_KEY]
    python py/lang.py check
    python py/lang.py unused
    python py/lang.py orphans
    python py/lang.py dynamic
"""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from pathlib import Path

# Allow `python py/lang.py` to import sibling module.
sys.path.insert(0, str(Path(__file__).resolve().parent))

from lang_dynamic import (  # noqa: E402
    collect_dynamic_catalog,
    is_explained_dynamic,
)

ROOT = Path(__file__).resolve().parent.parent
SRC_DIR = ROOT / "src"
UIKEYS_PATH = ROOT / "src" / "client" / "java" / "mchorse" / "bbs_mod" / "ui" / "UIKeys.java"
STRINGS_DIR = ROOT / "src" / "client" / "resources" / "assets" / "bbs" / "assets" / "strings"
EN_PATH = STRINGS_DIR / "en_us.json"
RU_PATH = STRINGS_DIR / "ru_ru.json"

# --- terminal colors ---------------------------------------------------------

_COLOR_ENABLED = False

# ASCII-only markers so Windows cp1252 consoles never crash on print.
MARK_OK = "[OK]"
MARK_BAD = "[!!]"
MARK_BULLET = "-"
MARK_ARROW = "->"


def configure_stdio() -> None:
    """Prefer UTF-8 on stdout/stderr; never raise on weird console encodings."""
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace")  # type: ignore[union-attr]
        except Exception:
            pass


def _enable_windows_console_vt() -> None:
    """Best-effort: enable VT processing on real Windows consoles (PowerShell/CMD).

    No-op under Git Bash/mintty (not a Win32 console handle). Failure must not
    disable colors — mintty and many hosts already speak ANSI natively.
    """
    if os.name != "nt":
        return
    try:
        import ctypes

        kernel32 = ctypes.windll.kernel32  # type: ignore[attr-defined]
        ENABLE_VIRTUAL_TERMINAL_PROCESSING = 0x0004
        for std_id in (-11, -12):  # stdout, stderr
            handle = kernel32.GetStdHandle(std_id)
            mode = ctypes.c_uint32()
            if kernel32.GetConsoleMode(handle, ctypes.byref(mode)) == 0:
                continue
            kernel32.SetConsoleMode(handle, mode.value | ENABLE_VIRTUAL_TERMINAL_PROCESSING)
    except Exception:
        pass


def _env_flag_on(name: str) -> bool:
    value = os.environ.get(name)
    if value is None or value == "":
        return False
    return value.strip().lower() not in ("0", "false", "no", "off")


def _is_msys_like() -> bool:
    """Git Bash / MSYS2 / Cygwin — Windows CPython often has isatty()==False here."""
    return bool(
        os.environ.get("MSYSTEM")
        or os.environ.get("MINGW_PREFIX")
        or os.environ.get("CYGWIN")
    )


def _term_looks_color_capable() -> bool:
    term = os.environ.get("TERM", "")
    return bool(term) and term != "dumb"


def should_use_color() -> bool:
    """Decide whether to emit ANSI codes (auto mode)."""
    # https://no-color.org/
    if os.environ.get("NO_COLOR"):
        return False
    # Common force switches (Node, many CLI tools)
    if _env_flag_on("FORCE_COLOR") or _env_flag_on("CLICOLOR_FORCE"):
        return True
    # Git Bash / mintty: isatty() is often False for native Windows Python, but
    # the terminal still renders ANSI. Prefer TERM + MSYSTEM over isatty().
    if _is_msys_like() and _term_looks_color_capable():
        return True
    if sys.stdout.isatty():
        return True
    # Windows Terminal sometimes keeps isatty False under wrappers.
    if os.environ.get("WT_SESSION") and _term_looks_color_capable():
        return True
    if os.environ.get("ANSICON") or os.environ.get("ConEmuANSI") == "ON":
        return True
    return False


def init_color(force: bool | None = None) -> None:
    """Enable or disable ANSI colors.

    force=True  -> always on
    force=False -> always off
    force=None  -> auto (TTY, Git Bash/MSYS, FORCE_COLOR, etc.; respects NO_COLOR)
    """
    global _COLOR_ENABLED
    if force is False:
        _COLOR_ENABLED = False
        return
    if force is True:
        _enable_windows_console_vt()
        _COLOR_ENABLED = True
        return
    if not should_use_color():
        _COLOR_ENABLED = False
        return
    _enable_windows_console_vt()
    _COLOR_ENABLED = True


def c(text: object, *codes: str) -> str:
    """Wrap text in ANSI codes when color is enabled."""
    s = str(text)
    if not _COLOR_ENABLED or not codes:
        return s
    return "".join(codes) + s + "\033[0m"


# Styles
BOLD = "\033[1m"
DIM = "\033[2m"
# Colors
RED = "\033[31m"
GREEN = "\033[32m"
YELLOW = "\033[33m"
BLUE = "\033[34m"
MAGENTA = "\033[35m"
CYAN = "\033[36m"
WHITE = "\033[37m"
BRIGHT_RED = "\033[91m"
BRIGHT_GREEN = "\033[92m"
BRIGHT_YELLOW = "\033[93m"
BRIGHT_BLUE = "\033[94m"
BRIGHT_MAGENTA = "\033[95m"
BRIGHT_CYAN = "\033[96m"
BRIGHT_WHITE = "\033[97m"


def style_header(text: str) -> str:
    return c(text, BOLD, BRIGHT_CYAN)


def style_ok(text: str) -> str:
    return c(text, BRIGHT_GREEN)


def style_bad(text: str) -> str:
    return c(text, BRIGHT_RED)


def style_warn(text: str) -> str:
    return c(text, BRIGHT_YELLOW)


def style_info(text: str) -> str:
    return c(text, BRIGHT_BLUE)


def style_dim(text: str) -> str:
    return c(text, DIM)


def style_field(text: str) -> str:
    return c(text, BOLD, BRIGHT_MAGENTA)


def style_key(text: str) -> str:
    return c(text, BRIGHT_CYAN)


def style_file(text: str) -> str:
    return c(text, BOLD, BRIGHT_BLUE)


def style_num(n: object) -> str:
    return c(str(n), BOLD, BRIGHT_WHITE)


def style_action(action: str) -> str:
    table = {
        "added": BRIGHT_GREEN,
        "updated": BRIGHT_YELLOW,
        "unchanged": DIM,
        "removed": BRIGHT_RED,
        "missing": BRIGHT_RED,
        "kept": BRIGHT_YELLOW,
    }
    code = table.get(action, WHITE)
    return c(action, code)


def style_none() -> str:
    return style_ok("(none)")


def style_arrow(left: str, right: str) -> str:
    return f"{left} {style_dim(MARK_ARROW)} {right}"

FIELD_RE = re.compile(
    r"^\s*public static final IKey ([A-Za-z_][A-Za-z0-9_]*) = (.+);\s*$"
)
L10N_RE = re.compile(r'^L10n\.lang\(\s*"((?:\\.|[^"\\])*)"\s*\)$')
# Non-translated constants also appear in the UIKeys field list (e.g. X/Y/Z).
CONSTANT_RE = re.compile(
    r'^IKey\.(?:constant|raw)\(\s*"((?:\\.|[^"\\])*)"\s*\)$'
)
START_RE = re.compile(r"(?m)^[ \t]*/\* @START \*/\s*$")
END_RE = re.compile(r"(?m)^[ \t]*/\* @END \*/\s*$")
FIELD_NAME_RE = re.compile(r"[A-Za-z_][A-Za-z0-9_]*")
KEY_COLLECTION_RE = re.compile(r'new KeyCollection\("([^"]+)"\)')


def die(message: str) -> None:
    print(f"{style_bad('error:')} {message}", file=sys.stderr)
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


def is_l10n_rhs(rhs: str) -> bool:
    return L10N_RE.match(rhs) is not None


def is_known_rhs(rhs: str) -> bool:
    return is_l10n_rhs(rhs) or CONSTANT_RE.match(rhs) is not None


def lang_key_from_rhs(field_name: str, rhs: str) -> str:
    l10n = L10N_RE.match(rhs)
    if l10n is None:
        die(f"field {field_name} is not an L10n.lang(...) entry: {rhs}")
    return java_unescape(l10n.group(1))


def field_lang_keys(fields: dict[str, str]) -> dict[str, str]:
    """Map field name -> lang key for L10n.lang fields only."""
    out: dict[str, str] = {}
    for name, rhs in fields.items():
        if not is_l10n_rhs(rhs):
            continue
        out[name] = lang_key_from_rhs(name, rhs)
    return out


def validate_fields_rhs(fields: dict[str, str]) -> list[str]:
    """Return field names whose RHS is not L10n.lang or IKey.constant/raw."""
    bad: list[str] = []
    for name, rhs in fields.items():
        if not is_known_rhs(rhs):
            bad.append(name)
    return bad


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


def field_name_from_lang_key(lang_key: str) -> str:
    """Derive a UIKeys field name from a lang key.

    Strips a known UI prefix, then turns dots/hyphens into UPPER_SNAKE.
    Examples:
      bbs.ui.film.foo_bar  -> FILM_FOO_BAR
      studio.ui.utility.x  -> UTILITY_X
      interpolations.linear -> INTERPOLATIONS_LINEAR
    """
    key = lang_key
    for prefix in ("bbs.ui.", "studio.ui.", "bbs.", "studio."):
        if key.startswith(prefix):
            key = key[len(prefix) :]
            break
    name = key.replace(".", "_").replace("-", "_").replace(":", "_").upper()
    if not name or not FIELD_NAME_RE.fullmatch(name):
        die(f"could not derive a valid field name from key: {lang_key}")
    if name[0].isdigit():
        die(f"derived field name starts with a digit: {name} (from {lang_key})")
    return name


def collect_uikeys_lang_keys(fields: dict[str, str]) -> tuple[set[str], dict[str, list[str]]]:
    """Return (unique keys, key -> list of field names that use it)."""
    key_to_fields: dict[str, list[str]] = {}
    for name, lang_key in field_lang_keys(fields).items():
        key_to_fields.setdefault(lang_key, []).append(name)
    return set(key_to_fields), key_to_fields


def iter_java_sources() -> list[Path]:
    if not SRC_DIR.is_dir():
        die(f"missing source directory: {SRC_DIR}")
    return sorted(SRC_DIR.rglob("*.java"))


def find_unused_fields(fields: dict[str, str]) -> list[str]:
    """UIKeys fields never referenced as UIKeys.NAME outside UIKeys.java."""
    sources: list[tuple[Path, str]] = []
    for path in iter_java_sources():
        if path.resolve() == UIKEYS_PATH.resolve():
            continue
        sources.append((path, path.read_text(encoding="utf-8", errors="ignore")))

    unused: list[str] = []
    for name in sorted(fields):
        needle = f"UIKeys.{name}"
        used = False
        for _path, text in sources:
            if needle in text:
                used = True
                break
        if not used:
            unused.append(name)
    return unused


def find_orphan_keys(
    en_keys: set[str],
    uikeys_keys: set[str],
    catalog,
) -> list[str]:
    """JSON keys not in UIKeys and not explained by the dynamic catalog."""
    orphans: list[str] = []
    for key in sorted(en_keys - uikeys_keys):
        if is_explained_dynamic(key, catalog) is None:
            orphans.append(key)
    return orphans


def find_missing_dynamic(catalog, en_keys: set[str], ru_keys: set[str]) -> tuple[list[str], list[str]]:
    """Dynamic keys expected from code but missing from en/ru."""
    expected = catalog.all_keys()
    missing_en = sorted(expected - en_keys)
    missing_ru = sorted(expected - ru_keys)
    return missing_en, missing_ru


def print_section(
    title: str,
    items: list[str],
    *,
    limit: int | None = None,
    bad: bool = False,
) -> None:
    count = style_num(len(items))
    if not items:
        title_s = style_ok(title)
    elif bad:
        title_s = style_bad(title)
    else:
        title_s = style_warn(title)
    print(f"{title_s} ({count}):")
    if not items:
        print(f"  {style_none()}")
        return
    shown = items if limit is None else items[:limit]
    for item in shown:
        print(f"  {style_dim(MARK_BULLET)} {item}")
    if limit is not None and len(items) > limit:
        print(f"  {style_dim(f'... and {len(items) - limit} more')}")


def print_kv(label: str, value: str, *, width: int = 18) -> None:
    print(f"{style_info(label.ljust(width))} {value}")


def print_status_line(label: str, ok: bool, detail: str = "") -> None:
    mark = style_ok(MARK_OK) if ok else style_bad(MARK_BAD)
    text = style_ok(label) if ok else style_bad(label)
    extra = f" {detail}" if detail else ""
    print(f"{mark} {text}{extra}")


def format_field_key(field: str, key: str) -> str:
    return style_arrow(style_field(field), style_key(key))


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
        # Same lang key on another field is allowed but warn-worthy at check time.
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

    print_kv("UIKeys.java:", f"{style_field(field_name)} ({style_action(java_action)})")
    print_kv("en_us.json:", f"{style_key(lang_key)} ({style_action(en_action)})")
    print_kv("ru_ru.json:", f"{style_key(lang_key)} ({style_action(ru_action)})")
    print_kv("use:", f"{style_field(f'UIKeys.{field_name}')}")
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

    non_l10n = [name for name in field_names if not is_l10n_rhs(fields[name])]
    if non_l10n:
        die(
            "cannot remove non-L10n.lang field(s) with this tool: "
            + ", ".join(non_l10n)
        )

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

    # Only delete a lang key from JSON if no remaining field still points at it.
    remaining_keys = set(field_lang_keys(fields).values())
    keys_to_delete = [k for k in lang_keys if k not in remaining_keys]

    json_paths = string_json_paths()
    json_actions: dict[str, list[str]] = {}

    for path in json_paths:
        data = load_json(path)
        actions: list[str] = []
        for lang_key in lang_keys:
            if lang_key not in keys_to_delete:
                actions.append(f"{lang_key} (kept; still referenced by another field)")
            elif lang_key in data:
                del data[lang_key]
                actions.append(f"{lang_key} (removed)")
            else:
                actions.append(f"{lang_key} (missing)")
        write_json(path, data)
        json_actions[path.name] = actions

    for field_name, lang_key in removed:
        print_kv(
            "UIKeys.java:",
            f"{format_field_key(field_name, lang_key)} ({style_action('removed')})",
        )

    for name in sorted(json_actions):
        for line in json_actions[name]:
            # line looks like "key (action...)"
            if " (" in line and line.endswith(")"):
                key_part, rest = line.rsplit(" (", 1)
                action_part = rest[:-1]
                # first word of action is the status token when present
                status = action_part.split(";", 1)[0].strip()
                if status in ("removed", "missing", "kept"):
                    colored_status = style_action(status)
                    if ";" in action_part:
                        colored_status = f"{colored_status}{style_dim(';' + action_part.split(';', 1)[1])}"
                    print_kv(f"{name}:", f"{style_key(key_part)} ({colored_status})")
                else:
                    print_kv(f"{name}:", f"{style_key(key_part)} ({style_dim(action_part)})")
            else:
                print_kv(f"{name}:", line)

    return 0


def cmd_rename(
    old_field: str,
    new_field: str | None,
    new_key: str | None,
    rename_refs: bool,
) -> int:
    validate_field_name(old_field)
    if new_field is None and new_key is None:
        die("rename requires --field and/or --key")
    if new_field is not None:
        validate_field_name(new_field)
    if new_key is not None:
        validate_lang_key(new_key)

    text, fields, block_start, end_end = read_uikeys_fields()
    if old_field not in fields:
        die(f"unknown UIKeys field: {old_field}")
    if not is_l10n_rhs(fields[old_field]):
        die(f"cannot rename non-L10n.lang field: {old_field}")

    old_key = lang_key_from_rhs(old_field, fields[old_field])
    target_field = new_field if new_field is not None else old_field
    target_key = new_key if new_key is not None else old_key

    if target_field != old_field and target_field in fields:
        die(f"target field already exists: {target_field}")

    # Apply field rename in UIKeys map.
    rhs = f'L10n.lang("{java_escape(target_key)}")'
    del fields[old_field]
    fields[target_field] = rhs
    write_uikeys_fields(text, fields, block_start, end_end)

    # Update JSON if the lang key changed.
    if target_key != old_key:
        remaining = set(field_lang_keys(fields).values())
        for path in string_json_paths():
            data = load_json(path)
            if old_key in data:
                if target_key in data and target_key != old_key:
                    # Keep existing target, drop old only if nothing else needs old.
                    if old_key not in remaining:
                        del data[old_key]
                        print_kv(
                            f"{path.name}:",
                            f"{style_key(old_key)} ({style_action('removed')}"
                            f"{style_dim('; ' + target_key + ' already present')})",
                        )
                    else:
                        print_kv(
                            f"{path.name}:",
                            f"{style_key(old_key)} ({style_action('kept')}"
                            f"{style_dim('; still referenced')})",
                        )
                else:
                    data[target_key] = data.pop(old_key)
                    print_kv(
                        f"{path.name}:",
                        style_arrow(style_key(old_key), style_key(target_key)),
                    )
            elif target_key not in data:
                die(f"{path.name}: missing both {old_key} and {target_key}")
            write_json(path, data)
    else:
        print_kv("JSON:", style_dim("lang key unchanged"))

    # Optionally rewrite UIKeys.OLD -> UIKeys.NEW in Java sources.
    ref_count = 0
    if rename_refs and target_field != old_field:
        old_ref = f"UIKeys.{old_field}"
        new_ref = f"UIKeys.{target_field}"
        for path in iter_java_sources():
            if path.resolve() == UIKEYS_PATH.resolve():
                continue
            src = path.read_text(encoding="utf-8")
            if old_ref not in src:
                continue
            n = src.count(old_ref)
            replaced = src.replace(old_ref, new_ref)
            path.write_text(
                with_native_newlines(src, replaced),
                encoding="utf-8",
                newline="",
            )
            ref_count += n
            print_kv(
                "refs:",
                f"{style_file(str(path.relative_to(ROOT)))} ({style_num(n)})",
            )

    print_kv(
        "UIKeys.java:",
        style_arrow(style_field(old_field), style_field(target_field)),
    )
    print_kv(
        "lang key:",
        style_arrow(style_key(old_key), style_key(target_key)),
    )
    if rename_refs and target_field != old_field:
        print_kv("code refs:", f"{style_num(ref_count)} replacement(s)")
    elif target_field != old_field and not rename_refs:
        print_kv(
            "note:",
            style_warn("pass --refs to rewrite UIKeys.FIELD usages in src/"),
        )
    return 0


def format_unused_item(name: str, fields: dict[str, str], mapping: dict[str, str]) -> str:
    if name in mapping:
        return format_field_key(name, mapping[name])
    return f"{style_field(name)} {style_dim('(constant)')}"


def cmd_unused() -> int:
    _, fields, _, _ = read_uikeys_fields()
    unused = find_unused_fields(fields)
    mapping = field_lang_keys(fields)

    print_section(
        "Unused UIKeys fields (no UIKeys.NAME reference outside UIKeys.java)",
        [format_unused_item(name, fields, mapping) for name in unused],
        bad=True,
    )
    return 1 if unused else 0


def cmd_orphans() -> int:
    _, fields, _, _ = read_uikeys_fields()
    uikeys_keys, _ = collect_uikeys_lang_keys(fields)
    en = load_json(EN_PATH)
    catalog = collect_dynamic_catalog()
    orphans = find_orphan_keys(set(en), uikeys_keys, catalog)

    explained = sorted(set(en) - uikeys_keys)
    by_source: dict[str, int] = {}
    for key in explained:
        label = is_explained_dynamic(key, catalog)
        if label is not None:
            by_source[label] = by_source.get(label, 0) + 1

    print_kv("en_us keys:", style_num(len(en)))
    print_kv("UIKeys lang keys:", style_num(len(uikeys_keys)))
    print_kv("dynamic catalog:", style_num(len(catalog.all_keys())))
    print_kv("not in UIKeys:", style_num(len(explained)))
    print(style_header("explained by dynamic catalog:"))
    for label, count in sorted(by_source.items(), key=lambda x: (-x[1], x[0])):
        print(f"  {style_dim(MARK_BULLET)} {style_info(label)}: {style_num(count)}")
    print_section(
        "Orphan keys (in en_us, not in UIKeys, not in dynamic catalog)",
        [style_key(key) for key in orphans],
        bad=True,
    )
    return 1 if orphans else 0


def cmd_dynamic() -> int:
    """List offline-expanded dynamic keys (Tier 2 catalog)."""
    catalog = collect_dynamic_catalog()
    total = len(catalog.all_keys())
    print(style_header("=== dynamic key catalog (offline) ==="))
    print_kv("total keys:", style_num(total))
    for source, count in catalog.counts():
        print(f"  {style_dim(MARK_BULLET)} {style_info(source)}: {style_num(count)}")
    print()
    for source, _count in catalog.counts():
        keys = sorted(catalog.by_source[source])
        print(style_header(f"{source} ({len(keys)}):"))
        for key in keys:
            print(f"  {style_dim(MARK_BULLET)} {style_key(key)}")
        print()
    return 0


def cmd_check(
    static_only: bool,
    fail_unused: bool,
    fail_orphans: bool,
    fail_dynamic: bool,
) -> int:
    problems = 0

    if not UIKEYS_PATH.is_file():
        die(f"missing file: {UIKEYS_PATH}")
    for path in (EN_PATH, RU_PATH):
        if not path.is_file():
            die(f"missing file: {path}")

    _, fields, _, _ = read_uikeys_fields()
    bad_rhs = validate_fields_rhs(fields)
    if bad_rhs:
        die(
            "unsupported UIKeys RHS (expected L10n.lang or IKey.constant/raw): "
            + ", ".join(bad_rhs)
        )

    uikeys_keys, key_to_fields = collect_uikeys_lang_keys(fields)
    constant_fields = sorted(name for name, rhs in fields.items() if not is_l10n_rhs(rhs))
    en = load_json(EN_PATH)
    ru = load_json(RU_PATH)
    en_keys = set(en)
    ru_keys = set(ru)

    print(style_header("=== static catalog (UIKeys <-> en_us <-> ru_ru) ==="))
    print_kv(
        "UIKeys fields:",
        f"{style_num(len(fields))} "
        f"({style_num(len(constant_fields))} constant, "
        f"{style_num(len(fields) - len(constant_fields))} L10n)",
    )
    print_kv("UIKeys keys:", style_num(len(uikeys_keys)))
    print_kv("en_us keys:", style_num(len(en_keys)))
    print_kv("ru_ru keys:", style_num(len(ru_keys)))
    if constant_fields:
        print_kv(
            "constants:",
            ", ".join(style_field(name) for name in constant_fields),
        )

    # Duplicate lang keys mapped by multiple fields.
    dupes = {k: names for k, names in key_to_fields.items() if len(names) > 1}
    print()
    if dupes:
        problems += 1
        print(style_bad(f"Duplicate UIKeys lang keys ({len(dupes)}):"))
        for key, names in sorted(dupes.items()):
            fields_s = ", ".join(style_field(n) for n in sorted(names))
            print(f"  {style_dim(MARK_BULLET)} {style_key(key)}: {fields_s}")
    else:
        print_status_line("Duplicate UIKeys lang keys", True, style_none())

    missing_en = sorted(uikeys_keys - en_keys)
    missing_ru = sorted(uikeys_keys - ru_keys)
    if missing_en:
        problems += 1
        print()
        print_section(
            "In UIKeys, missing from en_us",
            [style_key(k) for k in missing_en],
            bad=True,
        )
    else:
        print_status_line("In UIKeys, missing from en_us", True, style_none())

    if missing_ru:
        problems += 1
        print()
        print_section(
            "In UIKeys, missing from ru_ru",
            [style_key(k) for k in missing_ru],
            bad=True,
        )
    else:
        print_status_line("In UIKeys, missing from ru_ru", True, style_none())

    en_only = sorted(en_keys - ru_keys)
    ru_only = sorted(ru_keys - en_keys)
    if en_only:
        problems += 1
        print()
        print_section(
            "In en_us, missing from ru_ru",
            [style_key(k) for k in en_only],
            bad=True,
        )
    else:
        print_status_line("In en_us, missing from ru_ru", True, style_none())

    if ru_only:
        problems += 1
        print()
        print_section(
            "In ru_ru, missing from en_us",
            [style_key(k) for k in ru_only],
            bad=True,
        )
    else:
        print_status_line("In ru_ru, missing from en_us", True, style_none())

    # KeyCollections present in UIKeys (informational; keys are dynamic).
    uikeys_text = UIKEYS_PATH.read_text(encoding="utf-8")
    collections = KEY_COLLECTION_RE.findall(uikeys_text)
    if collections:
        print()
        print(style_header(f"KeyCollection templates ({len(collections)}):"))
        for template in collections:
            print(f"  {style_dim(MARK_BULLET)} {style_key(template)}")

    if static_only:
        print()
        print(style_header("=== summary ==="))
        print_kv("mode:", style_dim("static only (skipped unused / dynamic / orphans)"))
        print_kv(
            "problems:",
            style_bad(problems) if problems else style_ok(problems),
        )
        if problems == 0:
            print(style_ok("OK"))
        else:
            print(style_bad("FAILED"))
        return 1 if problems else 0

    print()
    print(style_header("=== unused UIKeys fields ==="))
    unused = find_unused_fields(fields)
    mapping = field_lang_keys(fields)
    if unused:
        if fail_unused:
            problems += 1
        print_section(
            "Unused fields",
            [format_unused_item(name, fields, mapping) for name in unused],
            bad=fail_unused,
        )
        if not fail_unused:
            print(style_warn("  (reported only; drop --allow-unused to fail)"))
    else:
        print_status_line("Unused fields", True, style_none())

    print()
    print(style_header("=== dynamic keys (offline catalog) ==="))
    catalog = collect_dynamic_catalog()
    expected_dynamic = catalog.all_keys()
    print_kv("catalog size:", style_num(len(expected_dynamic)))
    for source, count in catalog.counts():
        print(
            f"  {style_dim(MARK_BULLET)} {style_info(source)}: {style_num(count)}"
        )

    missing_dyn_en, missing_dyn_ru = find_missing_dynamic(catalog, en_keys, ru_keys)
    if missing_dyn_en:
        if fail_dynamic:
            problems += 1
        print()
        print_section(
            "Dynamic keys missing from en_us",
            [style_key(k) for k in missing_dyn_en],
            bad=fail_dynamic,
        )
        if not fail_dynamic:
            print(style_warn("  (reported only; drop --allow-dynamic to fail)"))
    else:
        print_status_line("Dynamic keys missing from en_us", True, style_none())

    if missing_dyn_ru:
        if fail_dynamic:
            problems += 1
        print()
        print_section(
            "Dynamic keys missing from ru_ru",
            [style_key(k) for k in missing_dyn_ru],
            bad=fail_dynamic,
        )
        if not fail_dynamic:
            print(style_warn("  (reported only; drop --allow-dynamic to fail)"))
    else:
        print_status_line("Dynamic keys missing from ru_ru", True, style_none())

    print()
    print(style_header("=== orphan JSON keys ==="))
    orphans = find_orphan_keys(en_keys, uikeys_keys, catalog)
    explained = sorted(en_keys - uikeys_keys)
    by_source: dict[str, int] = {}
    soft = 0
    for key in explained:
        label = is_explained_dynamic(key, catalog)
        if label is not None:
            by_source[label] = by_source.get(label, 0) + 1
            if label == "supporters":
                soft += 1
    print_kv("Keys not in UIKeys:", style_num(len(explained)))
    for label, count in sorted(by_source.items(), key=lambda x: (-x[1], x[0])):
        tag = style_dim("soft /") if label == "supporters" else style_dim("dynamic /")
        print(
            f"  {style_dim(MARK_BULLET)} {tag} {style_info(label)}: "
            f"{style_num(count)}"
        )
    if soft:
        print(style_dim(f"  (soft allowlist is not offline-expanded: supporters)"))
    if orphans:
        if fail_orphans:
            problems += 1
        print_section(
            "Orphans",
            [style_key(key) for key in orphans],
            bad=fail_orphans,
        )
        if not fail_orphans:
            print(style_warn("  (reported only; drop --allow-orphans to fail)"))
    else:
        print_status_line("Orphans", True, style_none())

    print()
    print(style_header("=== summary ==="))
    print_kv(
        "problems:",
        style_bad(problems) if problems else style_ok(problems),
    )
    if problems == 0:
        print(style_ok("OK"))
    else:
        print(style_bad("FAILED"))
    return 1 if problems else 0


def main(argv: list[str] | None = None) -> int:
    configure_stdio()

    # Color flags may appear before or after the subcommand.
    raw = list(sys.argv[1:] if argv is None else argv)
    force_color: bool | None = None
    if "--no-color" in raw:
        force_color = False
        raw = [a for a in raw if a != "--no-color"]
    elif "--color" in raw:
        force_color = True
        raw = [a for a in raw if a != "--color"]
    init_color(force_color)

    parser = argparse.ArgumentParser(
        description="Manage UI language strings in UIKeys.java and en_us/ru_ru JSON.",
        epilog=(
            "Color: auto on TTY, Git Bash/MSYS (TERM set), FORCE_COLOR; "
            "--color forces on; --no-color or NO_COLOR disables."
        ),
    )
    sub = parser.add_subparsers(dest="command", required=True)

    add_parser = sub.add_parser("add", help="Add or update a language field and strings")
    add_parser.add_argument(
        "--auto",
        action="store_true",
        help="Derive FIELD_NAME from lang_key (then args are: KEY EN RU)",
    )
    add_parser.add_argument(
        "args",
        nargs="+",
        help='Either FIELD KEY EN RU, or with --auto: KEY EN RU',
    )

    remove_parser = sub.add_parser("remove", help="Remove one or more language fields and strings")
    remove_parser.add_argument(
        "field_names",
        nargs="+",
        metavar="FIELD_NAME",
        help="One or more Java field names to remove",
    )

    rename_parser = sub.add_parser(
        "rename",
        help="Rename a UIKeys field and/or its lang key (updates JSON)",
    )
    rename_parser.add_argument("field_name", help="Existing UIKeys field name")
    rename_parser.add_argument("--field", dest="new_field", help="New field name")
    rename_parser.add_argument("--key", dest="new_key", help="New lang key")
    rename_parser.add_argument(
        "--refs",
        action="store_true",
        help="Also rewrite UIKeys.OLD_FIELD -> UIKeys.NEW_FIELD in src/**/*.java",
    )

    check_parser = sub.add_parser(
        "check",
        help="Verify UIKeys/en/ru sync, unused fields, and orphan JSON keys",
    )
    check_parser.add_argument(
        "--static-only",
        action="store_true",
        help="Only check UIKeys <-> en_us <-> ru_ru (skip unused and orphans)",
    )
    check_parser.add_argument(
        "--allow-unused",
        action="store_true",
        help="Report unused fields but do not fail the check",
    )
    check_parser.add_argument(
        "--allow-orphans",
        action="store_true",
        help="Report orphan JSON keys but do not fail the check",
    )
    check_parser.add_argument(
        "--allow-dynamic",
        action="store_true",
        help="Report missing dynamic keys but do not fail the check",
    )

    sub.add_parser("unused", help="List UIKeys fields with no code references")
    sub.add_parser(
        "orphans",
        help="List en_us keys not in UIKeys and not covered by dynamic catalog",
    )
    sub.add_parser(
        "dynamic",
        help="List offline-expanded dynamic keys (settings, clips, help, …)",
    )

    args = parser.parse_args(raw)

    if args.command == "add":
        if args.auto:
            if len(args.args) != 3:
                die("add --auto requires: KEY ENGLISH RUSSIAN")
            lang_key, english, russian = args.args
            field_name = field_name_from_lang_key(lang_key)
            print_kv("derived field:", style_field(field_name))
            return cmd_add(field_name, lang_key, english, russian)
        if len(args.args) != 4:
            die('add requires: FIELD_NAME KEY ENGLISH RUSSIAN (or --auto KEY ENGLISH RUSSIAN)')
        field_name, lang_key, english, russian = args.args
        return cmd_add(field_name, lang_key, english, russian)

    if args.command == "remove":
        return cmd_remove(args.field_names)

    if args.command == "rename":
        return cmd_rename(args.field_name, args.new_field, args.new_key, args.refs)

    if args.command == "check":
        return cmd_check(
            static_only=args.static_only,
            fail_unused=not args.allow_unused,
            fail_orphans=not args.allow_orphans,
            fail_dynamic=not args.allow_dynamic,
        )

    if args.command == "unused":
        return cmd_unused()

    if args.command == "orphans":
        return cmd_orphans()

    if args.command == "dynamic":
        return cmd_dynamic()

    die(f"unknown command: {args.command}")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
