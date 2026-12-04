#!/usr/bin/env python3
"""Offline expansion of dynamic BBS lang keys for py/lang.py check.

Sources (code only, no running game):
  - BBSSettings.register   -> bbs.config.* (module / category / values)
  - Keys + KeybindSettings -> keybinds.config.* title/tooltip
  - Clip factories         -> bbs.ui.camera.clips.bbs:*
  - ColorFilterType        -> camera filter / parameter labels
  - Interpolations         -> interpolations.*
  - Particle enums         -> snowstorm direction / facing / curve types
  - UIHelp.register        -> bbs.ui.help.*

"""

from __future__ import annotations

import re
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "src"

BBS_SETTINGS = SRC / "main/java/mchorse/bbs_mod/BBSSettings.java"
BBS_MOD = SRC / "main/java/mchorse/bbs_mod/BBSMod.java"
BBS_MOD_CLIENT = SRC / "client/java/mchorse/bbs_mod/BBSModClient.java"
KEYS_JAVA = SRC / "client/java/mchorse/bbs_mod/ui/Keys.java"
KEYBIND_SETTINGS = SRC / "client/java/mchorse/bbs_mod/ui/utils/keys/KeybindSettings.java"
INTERPOLATIONS = SRC / "main/java/mchorse/bbs_mod/utils/interps/Interpolations.java"
UI_HELP = SRC / "client/java/mchorse/bbs_mod/ui/help/UIHelp.java"
BILLBOARD_DIRECTION = (
    SRC / "client/java/mchorse/bbs_mod/particles/components/appearance/BillboardDirection.java"
)
CAMERA_FACING = (
    SRC / "client/java/mchorse/bbs_mod/particles/components/appearance/CameraFacing.java"
)
PARTICLE_CURVE = SRC / "client/java/mchorse/bbs_mod/particles/ParticleCurveType.java"
COLOR_FILTER_TYPE = SRC / "main/java/mchorse/bbs_mod/film/filters/ColorFilterType.java"

# Value* types with no config label/comment UI (no UIValueMap factory, or uses UIKeys).
SETTINGS_SKIP_VALUE_TYPES = frozenset(
    {
        "Colors",
        "StringKeys",
        "Sections",
        "EditorLayout",
        "OnionSkin",
        "KeyCombo",
    }
)

CATEGORY_RE = re.compile(r"\.category\(\s*\"([^\"]+)\"")
GET_VALUE_RE = re.compile(
    r"\.get(Boolean|Int|Float|Double|String|RL)\(\s*\"([^\"]+)\""
)
NEW_VALUE_RE = re.compile(r"new Value(\w+)\(\s*\"([^\"]+)\"")
INVISIBLE_CALL_RE = re.compile(r"\b(\w+)\.invisible\s*\(\s*\)")
CLIP_REGISTER_RE = re.compile(
    r"\.register\(\s*Link\.bbs\(\s*\"([^\"]+)\"\s*\)\s*,\s*\w+\.class\s*,\s*new ClipFactoryData"
)
INTERP_KEY_RE = re.compile(r"new (?:EasingInterp|BaseInterp)\(\s*\"([^\"]+)\"")
# Enum constants may share a line: A("a"), B("b");
ENUM_CONST_RE = re.compile(r"\b[A-Z][A-Z0-9_]*\(\s*\"([^\"]+)\"\s*\)")
COLOR_FILTER_RE = re.compile(r"\b[A-Z][A-Z0-9_]*\(\s*\"([^\"]+)\"\s*,")
FILTER_PARAMETER_RE = re.compile(r"(?:new Parameter|Parameter\.\w+)\(\s*\"([^\"]+)\"")
HELP_REGISTER_RE = re.compile(
    r"register\(\s*\"([^\"]+)\"\s*,\s*(?:Icons\.|UIKeys\.)"
)
CATEGORY_KEY_RE = re.compile(r"\.categoryKey\(\s*\"([^\"]+)\"\s*\)")
CATEGORY_ICON_RE = re.compile(r"CATEGORY_ICONS\.put\(\s*\"([^\"]+)\"")


@dataclass
class DynamicCatalog:
    """Expected dynamic lang keys, grouped by source label for reporting."""

    by_source: dict[str, set[str]] = field(default_factory=dict)

    def add(self, source: str, key: str) -> None:
        self.by_source.setdefault(source, set()).add(key)

    def all_keys(self) -> set[str]:
        out: set[str] = set()
        for keys in self.by_source.values():
            out |= keys
        return out

    def counts(self) -> list[tuple[str, int]]:
        return sorted(
            ((src, len(keys)) for src, keys in self.by_source.items()),
            key=lambda x: (-x[1], x[0]),
        )

    def source_of(self, lang_key: str) -> str | None:
        for source, keys in self.by_source.items():
            if lang_key in keys:
                return source
        return None


def _read(path: Path) -> str:
    if not path.is_file():
        return ""
    return path.read_text(encoding="utf-8")


def _method_body(text: str, method_sig: str) -> str:
    """Return body of a method whose signature contains method_sig."""
    idx = text.find(method_sig)
    if idx < 0:
        return ""
    brace = text.find("{", idx)
    if brace < 0:
        return ""
    depth = 0
    for i in range(brace, len(text)):
        ch = text[i]
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth == 0:
                return text[brace + 1 : i]
    return ""


def extract_bbs_settings(catalog: DynamicCatalog) -> None:
    text = _read(BBS_SETTINGS)
    body = _method_body(text, "public static void register(SettingsBuilder builder)")
    if not body:
        return

    module = "bbs"
    catalog.add("settings/module", f"{module}.config.title")

    current_category: str | None = None
    # path "category/value_id" -> emit label+comment?
    values: dict[str, bool] = {}
    categories: set[str] = set()
    last_path: str | None = None
    invisible_paths: set[str] = set()

    for raw_line in body.splitlines():
        line = raw_line.strip()
        if not line or line.startswith(("/*", "*", "//")):
            continue

        cat = CATEGORY_RE.search(line)
        if cat:
            current_category = cat.group(1)
            categories.add(current_category)
            last_path = None
            continue

        get_m = GET_VALUE_RE.search(line)
        if get_m and current_category is not None:
            value_id = get_m.group(2)
            path = f"{current_category}/{value_id}"
            values[path] = True
            last_path = path

        new_m = NEW_VALUE_RE.search(line)
        if new_m and current_category is not None:
            type_name, value_id = new_m.group(1), new_m.group(2)
            path = f"{current_category}/{value_id}"
            values[path] = type_name not in SETTINGS_SKIP_VALUE_TYPES
            last_path = path

        inv = INVISIBLE_CALL_RE.search(line)
        if inv and inv.group(1) != "getSettings" and last_path is not None:
            invisible_paths.add(last_path)

    for cat in categories:
        catalog.add("settings/category", f"{module}.config.{cat}.title")
        catalog.add("settings/category", f"{module}.config.{cat}.tooltip")

    for path, needs_keys in values.items():
        if not needs_keys or path in invisible_paths:
            continue
        cat, value_id = path.split("/", 1)
        base = f"{module}.config.{cat}.{value_id}"
        catalog.add("settings/value", base)
        catalog.add("settings/value", base + "-comment")


def extract_keybind_categories(catalog: DynamicCatalog) -> None:
    catalog.add("settings/module", "keybinds.config.title")

    categories: set[str] = {"all"}
    categories.update(CATEGORY_KEY_RE.findall(_read(KEYS_JAVA)))
    categories.update(CATEGORY_ICON_RE.findall(_read(KEYBIND_SETTINGS)))

    for cat in categories:
        catalog.add("keybinds/category", f"keybinds.config.{cat}.title")
        catalog.add("keybinds/category", f"keybinds.config.{cat}.tooltip")


def extract_clips(catalog: DynamicCatalog) -> None:
    paths: set[str] = set()
    for path in (BBS_MOD, BBS_MOD_CLIENT):
        paths.update(CLIP_REGISTER_RE.findall(_read(path)))
    for p in paths:
        catalog.add("camera clips", f"bbs.ui.camera.clips.bbs:{p}")


def extract_color_filters(catalog: DynamicCatalog) -> None:
    text = _read(COLOR_FILTER_TYPE)

    for filter_id in COLOR_FILTER_RE.findall(text):
        catalog.add("camera filters", f"bbs.ui.camera.panels.filter.filters.{filter_id}")

    for parameter_id in FILTER_PARAMETER_RE.findall(text):
        catalog.add("camera filter parameters", f"bbs.ui.camera.panels.filter.parameters.{parameter_id}")


def extract_interpolations(catalog: DynamicCatalog) -> None:
    for key in INTERP_KEY_RE.findall(_read(INTERPOLATIONS)):
        catalog.add("interpolations", f"interpolations.{key}")


def extract_particle_enums(catalog: DynamicCatalog) -> None:
    specs = [
        (
            BILLBOARD_DIRECTION,
            "snowstorm direction",
            "bbs.ui.snowstorm.general.direction.{id}",
        ),
        (
            CAMERA_FACING,
            "snowstorm facing",
            "bbs.ui.snowstorm.general.facing.{id}",
        ),
        (
            PARTICLE_CURVE,
            "snowstorm curve types",
            "bbs.ui.snowstorm.curves.types.{id}",
        ),
    ]
    for path, source, template in specs:
        for enum_id in ENUM_CONST_RE.findall(_read(path)):
            catalog.add(source, template.replace("{id}", enum_id))


def extract_help(catalog: DynamicCatalog) -> None:
    for key in HELP_REGISTER_RE.findall(_read(UI_HELP)):
        catalog.add("help body", f"bbs.ui.help.{key}")


def collect_dynamic_catalog() -> DynamicCatalog:
    catalog = DynamicCatalog()
    extract_bbs_settings(catalog)
    extract_keybind_categories(catalog)
    extract_clips(catalog)
    extract_color_filters(catalog)
    extract_interpolations(catalog)
    extract_particle_enums(catalog)
    extract_help(catalog)
    return catalog


def is_explained_dynamic(lang_key: str, catalog: DynamicCatalog) -> str | None:
    """Return source label if the key is in the offline dynamic catalog."""
    return catalog.source_of(lang_key)
