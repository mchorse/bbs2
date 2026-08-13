#!/usr/bin/env python3
"""GUI editor for English and Russian BBS UI strings.

Usage:
    python py/lang_editor.py
"""

from __future__ import annotations

import os
import sys
import tkinter as tk
from dataclasses import dataclass
from pathlib import Path
from tkinter import messagebox, simpledialog, ttk

sys.path.insert(0, str(Path(__file__).resolve().parent))

from lang import EN_PATH, RU_PATH, ROOT, load_json, write_json  # noqa: E402

COLUMNS = ("key", "en", "ru")
COL_TITLES = {"key": "Key", "en": "English", "ru": "Russian"}


@dataclass
class Row:
    key: str
    en: str
    ru: str
    orig_key: str
    orig_en: str
    orig_ru: str
    is_new: bool = False

    def is_modified(self) -> bool:
        if self.is_new:
            return True
        return self.key != self.orig_key or self.en != self.orig_en or self.ru != self.orig_ru

    def accept(self) -> None:
        self.orig_key = self.key
        self.orig_en = self.en
        self.orig_ru = self.ru
        self.is_new = False


def _enable_windows_dpi() -> None:
    if os.name != "nt":
        return
    try:
        import ctypes

        ctypes.windll.shcore.SetProcessDpiAwareness(1)
    except Exception:
        try:
            import ctypes

            ctypes.windll.user32.SetProcessDPIAware()
        except Exception:
            pass


def preview(value: str) -> str:
    return value.replace("\r\n", "\n").replace("\r", "\n").replace("\n", " ↵ ")


def _allow_tree_tag_colors(style: ttk.Style) -> None:
    def stripped(option: str) -> list:
        return [
            elm
            for elm in style.map("Treeview", query_opt=option)
            if elm[:2] != ("!disabled", "!selected")
        ]

    try:
        style.map("Treeview", foreground=stripped("foreground"), background=stripped("background"))
    except tk.TclError:
        pass


class LangEditor:
    def __init__(self, root: tk.Tk) -> None:
        self.root = root
        self.rows: dict[str, Row] = {}
        self.order: list[str] = []
        self.dirty = False
        self._seq = 0
        self._editor: tk.Widget | None = None
        self._edit_iid: str | None = None
        self._edit_col: str | None = None
        self._filter_after: str | None = None

        root.title("BBS lang editor")
        root.geometry("1280x760")
        root.minsize(800, 480)
        root.protocol("WM_DELETE_WINDOW", self.on_close)

        self._build_menu()
        self._build_toolbar()
        self._build_table()
        self._build_status()
        self._bind_keys()
        self.reload(force=True)

    def _build_menu(self) -> None:
        menubar = tk.Menu(self.root)
        file_menu = tk.Menu(menubar, tearoff=False)
        file_menu.add_command(label="Save", accelerator="Ctrl+S", command=self.save)
        file_menu.add_command(label="Reload", accelerator="F5", command=self.reload)
        file_menu.add_separator()
        file_menu.add_command(label="Exit", command=self.on_close)
        menubar.add_cascade(label="File", menu=file_menu)

        edit_menu = tk.Menu(menubar, tearoff=False)
        edit_menu.add_command(label="Add key", accelerator="Ctrl+N", command=self.add_key)
        edit_menu.add_command(
            label="Delete selected", accelerator="Delete", command=self.delete_selected
        )
        edit_menu.add_separator()
        edit_menu.add_command(label="Find", accelerator="Ctrl+F", command=self.focus_search)
        menubar.add_cascade(label="Edit", menu=edit_menu)
        self.root.config(menu=menubar)

    def _build_toolbar(self) -> None:
        bar = ttk.Frame(self.root, padding=(8, 6, 8, 4))
        bar.pack(fill=tk.X)
        ttk.Button(bar, text="Save", command=self.save).pack(side=tk.LEFT)
        ttk.Button(bar, text="Add key", command=self.add_key).pack(side=tk.LEFT, padx=(6, 0))
        ttk.Button(bar, text="Delete", command=self.delete_selected).pack(side=tk.LEFT, padx=(6, 0))

        self.incomplete_var = tk.BooleanVar(value=False)
        ttk.Checkbutton(
            bar,
            text="Incomplete only",
            variable=self.incomplete_var,
            command=self.apply_filter,
        ).pack(side=tk.RIGHT)

        ttk.Label(bar, text="Search:").pack(side=tk.LEFT, padx=(16, 4))
        self.search_var = tk.StringVar()
        self.search_var.trace_add("write", self._on_search_changed)
        self.search = ttk.Entry(bar, textvariable=self.search_var, width=40)
        self.search.pack(side=tk.LEFT, fill=tk.X, expand=True)

    def _build_table(self) -> None:
        wrap = ttk.Frame(self.root, padding=(8, 0, 8, 0))
        wrap.pack(fill=tk.BOTH, expand=True)
        _allow_tree_tag_colors(ttk.Style(self.root))

        self.tree = ttk.Treeview(
            wrap,
            columns=COLUMNS,
            show="headings",
            selectmode="extended",
        )
        for col in COLUMNS:
            self.tree.heading(col, text=COL_TITLES[col], command=lambda c=col: self.sort_by(c))
        self.tree.column("key", width=360, minwidth=140, stretch=False, anchor=tk.W)
        self.tree.column("en", width=430, minwidth=140, stretch=True, anchor=tk.W)
        self.tree.column("ru", width=430, minwidth=140, stretch=True, anchor=tk.W)

        yscroll = ttk.Scrollbar(wrap, orient=tk.VERTICAL, command=self._on_yview)
        xscroll = ttk.Scrollbar(wrap, orient=tk.HORIZONTAL, command=self.tree.xview)
        self.tree.configure(yscrollcommand=yscroll.set, xscrollcommand=xscroll.set)

        self.tree.grid(row=0, column=0, sticky="nsew")
        yscroll.grid(row=0, column=1, sticky="ns")
        xscroll.grid(row=1, column=0, sticky="ew")
        wrap.rowconfigure(0, weight=1)
        wrap.columnconfigure(0, weight=1)

        self.tree.tag_configure("incomplete", background="#fff3cd")
        self.tree.tag_configure("modified", background="#c8e6c9")
        self.tree.tag_configure("modified_incomplete", background="#dcedc8")
        self.tree.bind("<Double-1>", self.on_double_click)
        self.tree.bind("<Return>", self.on_return)
        self.tree.bind("<F2>", self.on_return)
        self.tree.bind("<Delete>", self.delete_selected)
        self.tree.bind("<Button-1>", self.on_click, add="+")

    def _build_status(self) -> None:
        self.status = ttk.Label(self.root, anchor=tk.W, padding=(8, 4, 8, 6))
        self.status.pack(fill=tk.X)

    def _bind_keys(self) -> None:
        self.root.bind_all("<Control-s>", self._on_ctrl_s)
        self.root.bind_all("<Control-S>", self._on_ctrl_s)
        self.root.bind_all("<Control-n>", self._on_ctrl_n)
        self.root.bind_all("<Control-N>", self._on_ctrl_n)
        self.root.bind_all("<Control-f>", self._on_ctrl_f)
        self.root.bind_all("<Control-F>", self._on_ctrl_f)
        self.root.bind("<F5>", lambda _e: self.reload())

    def _on_ctrl_s(self, _event: tk.Event | None = None) -> str:
        self.save()
        return "break"

    def _on_ctrl_n(self, _event: tk.Event | None = None) -> str:
        self.add_key()
        return "break"

    def _on_ctrl_f(self, _event: tk.Event | None = None) -> str:
        self.focus_search()
        return "break"

    def _on_yview(self, *args: object) -> None:
        self.commit_edit()
        self.tree.yview(*args)

    def _on_search_changed(self, *_args: object) -> None:
        if self._filter_after is not None:
            self.root.after_cancel(self._filter_after)
        self._filter_after = self.root.after(120, self.apply_filter)

    def focus_search(self) -> None:
        self.search.focus_set()
        self.search.selection_range(0, tk.END)

    def next_id(self) -> str:
        self._seq += 1
        return f"r{self._seq}"

    def set_dirty(self, dirty: bool) -> None:
        self.dirty = dirty
        mark = "* " if dirty else ""
        self.root.title(f"{mark}BBS lang editor")
        self.refresh_status()

    def refresh_status(self) -> None:
        total = len(self.order)
        incomplete = sum(1 for iid in self.order if not self.rows[iid].en or not self.rows[iid].ru)
        modified = sum(1 for iid in self.order if self.rows[iid].is_modified())
        visible = len(self.tree.get_children())
        parts = [f"{total} keys"]
        if visible != total:
            parts.append(f"{visible} shown")
        if modified:
            parts.append(f"{modified} modified")
        if incomplete:
            parts.append(f"{incomplete} incomplete")
        parts.append("unsaved" if self.dirty else "saved")
        try:
            rel = EN_PATH.parent.relative_to(ROOT)
        except ValueError:
            rel = EN_PATH.parent
        parts.append(str(rel).replace("\\", "/"))
        self.status.configure(text="  |  ".join(parts))

    def row_tags(self, row: Row) -> tuple[str, ...]:
        incomplete = not row.en or not row.ru
        if row.is_modified() and incomplete:
            return ("modified_incomplete",)
        if row.is_modified():
            return ("modified",)
        if incomplete:
            return ("incomplete",)
        return ()

    def display_values(self, row: Row) -> tuple[str, str, str]:
        return preview(row.key), preview(row.en), preview(row.ru)

    def refresh_item(self, iid: str) -> None:
        row = self.rows[iid]
        self.tree.item(iid, values=self.display_values(row), tags=self.row_tags(row))

    def confirm_discard(self) -> bool:
        if not self.dirty:
            return True
        return messagebox.askyesno(
            "Unsaved changes",
            "Discard unsaved changes?",
            parent=self.root,
        )

    def reload(self, force: bool = False) -> None:
        self.commit_edit()
        if not force and not self.confirm_discard():
            return
        try:
            en = load_json(EN_PATH)
            ru = load_json(RU_PATH)
        except Exception as exc:
            messagebox.showerror("Load failed", str(exc), parent=self.root)
            return

        if self.order:
            self.tree.delete(*self.order)
        self.rows.clear()
        self.order.clear()
        for key in sorted(set(en) | set(ru)):
            iid = self.next_id()
            english = str(en.get(key, ""))
            russian = str(ru.get(key, ""))
            self.rows[iid] = Row(
                key=key,
                en=english,
                ru=russian,
                orig_key=key,
                orig_en=english,
                orig_ru=russian,
            )
            self.order.append(iid)
            self.tree.insert("", tk.END, iid=iid, values=self.display_values(self.rows[iid]), tags=self.row_tags(self.rows[iid]))
        self.set_dirty(False)
        self.apply_filter()

    def collect(self) -> tuple[dict[str, str], dict[str, str]]:
        en: dict[str, str] = {}
        ru: dict[str, str] = {}
        for iid in self.order:
            row = self.rows[iid]
            key = row.key.strip()
            if not key:
                raise ValueError("A row has an empty key.")
            if key in en:
                raise ValueError(f'Duplicate key: "{key}"')
            en[key] = row.en
            ru[key] = row.ru
        return en, ru

    def save(self) -> None:
        self.commit_edit()
        try:
            en, ru = self.collect()
            write_json(EN_PATH, en)
            write_json(RU_PATH, ru)
        except Exception as exc:
            messagebox.showerror("Save failed", str(exc), parent=self.root)
            return
        for iid, row in self.rows.items():
            row.accept()
            self.refresh_item(iid)
        self.set_dirty(False)
        self.status.configure(text=f"Saved {len(en)} keys to en_us.json and ru_ru.json")
        self.root.after(1600, self.refresh_status)

    def on_close(self) -> None:
        self.commit_edit()
        if not self.confirm_discard():
            return
        self.root.destroy()

    def apply_filter(self) -> None:
        self.commit_edit()
        self._filter_after = None
        query = self.search_var.get().strip().lower()
        incomplete_only = self.incomplete_var.get()
        shown: list[str] = []
        for iid in self.order:
            row = self.rows[iid]
            if incomplete_only and row.en and row.ru:
                self.tree.detach(iid)
                continue
            if query and query not in f"{row.key}\n{row.en}\n{row.ru}".lower():
                self.tree.detach(iid)
                continue
            shown.append(iid)
        for i, iid in enumerate(shown):
            self.tree.reattach(iid, "", i)
        self.refresh_status()

    def sort_by(self, column: str) -> None:
        self.commit_edit()
        reverse = getattr(self, "_sort_col", None) == column and not getattr(self, "_sort_rev", False)
        self._sort_col = column
        self._sort_rev = reverse

        def value(iid: str) -> str:
            return getattr(self.rows[iid], column).lower()

        self.order.sort(key=value, reverse=reverse)
        self.apply_filter()

    def selected_iids(self) -> list[str]:
        return [iid for iid in self.tree.selection() if iid in self.rows]

    def add_key(self) -> None:
        self.commit_edit()
        key = simpledialog.askstring("Add key", "Language key:", parent=self.root)
        if key is None:
            return
        key = key.strip()
        if not key:
            messagebox.showerror("Add key", "Key must not be empty.", parent=self.root)
            return
        for iid, row in self.rows.items():
            if row.key == key:
                self.tree.selection_set(iid)
                self.tree.see(iid)
                messagebox.showinfo("Add key", f'Key already exists:\n{key}', parent=self.root)
                return
        iid = self.next_id()
        self.rows[iid] = Row(
            key=key,
            en="",
            ru="",
            orig_key=key,
            orig_en="",
            orig_ru="",
            is_new=True,
        )
        self.order.insert(0, iid)
        self.tree.insert("", 0, iid=iid, values=self.display_values(self.rows[iid]), tags=self.row_tags(self.rows[iid]))
        self.tree.selection_set(iid)
        self.tree.focus(iid)
        self.tree.see(iid)
        self.set_dirty(True)
        self.start_edit(iid, "en")

    def delete_selected(self, event: tk.Event | None = None) -> str | None:
        if self._editor is not None:
            return None
        if event is not None and event.widget is not self.tree:
            return None
        iids = self.selected_iids()
        if not iids:
            return "break"
        label = self.rows[iids[0]].key if len(iids) == 1 else f"{len(iids)} keys"
        if not messagebox.askyesno("Delete", f"Delete {label}?", parent=self.root):
            return "break"
        remove = set(iids)
        self.order = [iid for iid in self.order if iid not in remove]
        for iid in iids:
            self.tree.delete(iid)
            del self.rows[iid]
        self.set_dirty(True)
        return "break"

    def on_click(self, _event: tk.Event) -> None:
        if self._editor is not None:
            self.commit_edit()

    def on_double_click(self, event: tk.Event) -> str | None:
        if self.tree.identify_region(event.x, event.y) != "cell":
            return None
        col_id = self.tree.identify_column(event.x)
        iid = self.tree.identify_row(event.y)
        if not iid or col_id not in ("#1", "#2", "#3"):
            return None
        self.start_edit(iid, COLUMNS[int(col_id[1:]) - 1])
        return "break"

    def on_return(self, _event: tk.Event | None = None) -> str:
        if self._editor is not None:
            return "break"
        iid = self.tree.focus()
        if iid in self.rows:
            self.start_edit(iid, "en")
        return "break"

    def start_edit(self, iid: str, column: str) -> None:
        self.commit_edit()
        if iid not in self.rows or column not in COLUMNS:
            return
        self.tree.see(iid)
        self.root.update_idletasks()
        bbox = self.tree.bbox(iid, column)
        if not bbox:
            return
        x, y, width, height = bbox
        value = getattr(self.rows[iid], column)
        multiline = "\n" in value
        if multiline:
            lines = min(8, value.count("\n") + 2)
            widget: tk.Widget = tk.Text(self.tree, wrap="word", undo=True, height=lines)
            widget.insert("1.0", value)
            widget.place(x=x, y=y, width=max(width, 280), height=max(height * lines, 48))
            widget.bind("<Control-Return>", lambda _e: self._commit_and_next(False))
            widget.bind("<Escape>", lambda _e: self.cancel_edit())
        else:
            widget = ttk.Entry(self.tree)
            widget.insert(0, value)
            widget.selection_range(0, tk.END)
            widget.place(x=x, y=y, width=max(width, 40), height=height)
            widget.bind("<Return>", lambda _e: self._commit_and_next(False))
            widget.bind("<Tab>", lambda _e: self._commit_and_next(False))
            widget.bind("<Shift-Tab>", lambda _e: self._commit_and_next(True))
            widget.bind("<ISO_Left_Tab>", lambda _e: self._commit_and_next(True))
            widget.bind("<Escape>", lambda _e: self.cancel_edit())
        widget.bind("<FocusOut>", lambda _e: self.commit_edit())
        widget.focus_set()
        self._editor = widget
        self._edit_iid = iid
        self._edit_col = column

    def cancel_edit(self, _event: tk.Event | None = None) -> str:
        widget = self._editor
        self._editor = None
        self._edit_iid = None
        self._edit_col = None
        if widget is not None:
            widget.destroy()
        self.tree.focus_set()
        return "break"

    def commit_edit(self) -> None:
        if self._editor is None or self._edit_iid is None or self._edit_col is None:
            return
        widget = self._editor
        iid = self._edit_iid
        column = self._edit_col
        if isinstance(widget, tk.Text):
            value = widget.get("1.0", "end-1c")
        else:
            value = widget.get()
        self._editor = None
        self._edit_iid = None
        self._edit_col = None
        widget.destroy()
        if iid not in self.rows:
            return
        row = self.rows[iid]
        if getattr(row, column) == value:
            return
        setattr(row, column, value)
        self.refresh_item(iid)
        self.set_dirty(True)

    def _commit_and_next(self, backward: bool) -> str:
        iid = self._edit_iid
        column = self._edit_col
        self.commit_edit()
        if iid is None or column is None:
            return "break"
        visible = list(self.tree.get_children(""))
        if iid not in visible:
            return "break"
        col_i = COLUMNS.index(column)
        row_i = visible.index(iid)
        step = -1 if backward else 1
        col_i += step
        if col_i < 0:
            col_i = len(COLUMNS) - 1
            row_i -= 1
        elif col_i >= len(COLUMNS):
            col_i = 0
            row_i += 1
        if 0 <= row_i < len(visible):
            next_iid = visible[row_i]
            self.tree.selection_set(next_iid)
            self.tree.focus(next_iid)
            self.start_edit(next_iid, COLUMNS[col_i])
        return "break"


def main() -> int:
    _enable_windows_dpi()
    root = tk.Tk()
    LangEditor(root)
    root.mainloop()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
