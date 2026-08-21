#!/usr/bin/env python3
"""Remove multiline Java comments that contain certain trigger strings.

Usage:
    python py/strip_comments.py path/to/dir
    python py/strip_comments.py path/to/dir --dry-run

Walks every .java file under the given directory (recursive). For each file,
removes block comments (/* ... */ and /** ... */) whose body contains any of:
    —, reconcile, transient

String and char literals are left alone. After a comment is removed, adjacent
whitespace is trimmed so you do not get an empty leftover line (the preceding
newline / indent that only existed for that comment is dropped too).

Does not run on anything by itself — you pass the directory explicitly.
"""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

# Substrings that mark a multiline comment for removal (case-sensitive).
TRIGGERS = ("—", "reconcile", "transient")


def find_block_comments(source: str) -> list[tuple[int, int]]:
    """Return (start, end) spans of /* ... */ comments outside string/char literals."""
    spans: list[tuple[int, int]] = []
    i = 0
    n = len(source)

    while i < n:
        ch = source[i]

        # Line comment: skip to EOL
        if ch == "/" and i + 1 < n and source[i + 1] == "/":
            i += 2
            while i < n and source[i] not in "\r\n":
                i += 1
            continue

        # Block comment
        if ch == "/" and i + 1 < n and source[i + 1] == "*":
            start = i
            i += 2
            while i + 1 < n and not (source[i] == "*" and source[i + 1] == "/"):
                i += 1
            if i + 1 >= n:
                spans.append((start, n))
                break
            i += 2
            spans.append((start, i))
            continue

        # Java text block """ ... """
        if ch == '"' and i + 2 < n and source[i : i + 3] == '"""':
            i += 3
            while i + 2 < n and source[i : i + 3] != '"""':
                i += 1
            i = min(i + 3, n)
            continue

        # Ordinary string "
        if ch == '"':
            i += 1
            while i < n:
                if source[i] == "\\":
                    i += 2
                    continue
                if source[i] == '"':
                    i += 1
                    break
                i += 1
            continue

        # Char literal '
        if ch == "'":
            i += 1
            while i < n:
                if source[i] == "\\":
                    i += 2
                    continue
                if source[i] == "'":
                    i += 1
                    break
                i += 1
            continue

        i += 1

    return spans


def _newline_len_before(source: str, index: int) -> int:
    """Length of one newline ending just before index, or 0."""
    if index >= 2 and source[index - 2 : index] == "\r\n":
        return 2
    if index >= 1 and source[index - 1] in "\r\n":
        return 1
    return 0


def _newline_len_at(source: str, index: int) -> int:
    """Length of one newline starting at index, or 0."""
    if index + 1 < len(source) and source[index : index + 2] == "\r\n":
        return 2
    if index < len(source) and source[index] in "\r\n":
        return 1
    return 0


def _line_start(source: str, index: int) -> int:
    """Index of the first character of the line that contains index."""
    i = index
    while i > 0 and source[i - 1] not in "\r\n":
        i -= 1
    return i


def expand_removal_span(source: str, start: int, end: int) -> tuple[int, int]:
    """Widen [start, end) so removing it does not leave a blank line or stray indent.

    - Eat spaces/tabs immediately before the comment on the same line.
    - If the comment is the only content on its line(s), drop that whole line
      (indent + comment + trailing newline) so nothing blank remains.
    - If a blank line sat immediately above that full-line comment, drop it too
      (avoids an extra empty line after removal).
    - Inline comments (code on the same line before /*) only drop the comment
      and spaces around it; the line's trailing newline stays.
    """
    left = start
    while left > 0 and source[left - 1] in " \t":
        left -= 1

    at_line_start = left == 0 or source[left - 1] in "\r\n"

    right = end
    while right < len(source) and source[right] in " \t":
        right += 1

    if at_line_start:
        # Full-line comment: consume the line break after it so the line vanishes.
        nl = _newline_len_at(source, right)
        if nl:
            right += nl

        # Drop one blank line above, if present (only whitespace, or truly empty).
        if left > 0:
            prev_nl = _newline_len_before(source, left)
            if prev_nl:
                blank_nl_index = left - prev_nl
                blank_start = _line_start(source, blank_nl_index)
                # Content of the previous line excludes its terminating newline.
                blank_content = source[blank_start:blank_nl_index]
                if blank_content.strip() == "":
                    left = blank_start

    return left, right


def should_remove(comment_body: str) -> bool:
    return any(trigger in comment_body for trigger in TRIGGERS)


def process_source(source: str) -> tuple[str, int]:
    spans = find_block_comments(source)
    to_remove: list[tuple[int, int]] = []

    for start, end in spans:
        if should_remove(source[start:end]):
            to_remove.append(expand_removal_span(source, start, end))

    if not to_remove:
        return source, 0

    to_remove.sort(key=lambda s: s[0])
    merged: list[tuple[int, int]] = []
    for span in to_remove:
        if merged and span[0] <= merged[-1][1]:
            merged[-1] = (merged[-1][0], max(merged[-1][1], span[1]))
        else:
            merged.append(span)

    parts: list[str] = []
    cursor = 0
    for left, right in merged:
        parts.append(source[cursor:left])
        cursor = right
    parts.append(source[cursor:])

    return "".join(parts), len(merged)


def with_native_newlines(original: str, text: str) -> str:
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    if "\r\n" in original:
        return text.replace("\n", "\r\n")
    return text


def iter_java_files(root: Path) -> list[Path]:
    if root.is_file() and root.suffix == ".java":
        return [root]
    if not root.is_dir():
        return []
    return sorted(root.rglob("*.java"))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description=(
            "Remove multiline /* */ comments that contain —, reconcile, or transient "
            "from all .java files under a directory."
        )
    )
    parser.add_argument(
        "directory",
        type=Path,
        help="Directory (or single .java file) to process recursively",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Report files that would change without writing",
    )
    args = parser.parse_args(argv)

    root = args.directory.resolve()
    if not root.exists():
        print(f"error: path does not exist: {root}", file=sys.stderr)
        return 1

    files = iter_java_files(root)
    if not files:
        print(f"No .java files under {root}")
        return 0

    changed_files = 0
    removed_total = 0

    for path in files:
        original = path.read_text(encoding="utf-8")
        updated, removed = process_source(original)
        if removed == 0:
            continue

        changed_files += 1
        removed_total += removed
        rel = path
        try:
            rel = path.relative_to(Path.cwd())
        except ValueError:
            pass

        if args.dry_run:
            print(f"would edit {rel} ({removed} comment(s))")
        else:
            path.write_text(
                with_native_newlines(original, updated),
                encoding="utf-8",
                newline="",
            )
            print(f"edited {rel} ({removed} comment(s))")

    action = "would change" if args.dry_run else "changed"
    print(f"{action} {changed_files} file(s), {removed_total} comment(s) total")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
