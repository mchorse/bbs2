# Dockable layouts

How BBS editors arrange resizable, drag-to-dock panels (film editor, particle editor). This document is for adding the same system to a new dashboard panel.

Primary references:

| Host | Role |
|------|------|
| `ui/particles/UIParticleSchemePanel` | Simple one-layout dock (best starting point) |
| `ui/film/UIFilmPanel` + `FilmLayoutCoordinator` | Film with camera/replay dual layouts, ensure, extras |
| `ui/dashboard/utils/UILayoutCoordinator` | Shared lock button, presets menu, mount helpers |
| `ui/framework/elements/layout/UIDockLayout` | Dock engine (splitters, tabs, drag/drop, lock) |
| `settings/values/ui/ValueEditorLayout` | Persistent layout trees + splitter ratios |
| `settings/values/ui/layout/EditorLayoutNode` | Tree model: splitter / panel / stack |
| `settings/values/ui/layout/EditorLayoutUtils` | Defaults, tree edits, drop zones, splitter handles |

---

## 1. Mental model

A dockable editor is **not** a fixed flex tree of sidebars. It is:

1. A set of **named panels** (`"preview"`, `"molang"`, …) registered on `UIDockLayout`.
2. An **immutable-ish tree** (`EditorLayoutNode`) that says how those panels fill space.
3. An **`ILayoutSource`** that loads/saves that tree (and live splitter ratios) into settings.
4. Optional **chrome**: lock button, layout presets, reset, Ctrl+Tab cycling.

```
┌─ host panel (UIDataDashboardPanel / UIFilmPanel) ─────────────┐
│  editor area (UIElement)                                      │
│  ┌─ UIDockLayout (full) ───────────────────────────────────┐  │
│  │  panels by id · drag handles · splitter handles · tabs  │  │
│  │  layout root from ILayoutSource                         │  │
│  └─────────────────────────────────────────────────────────┘  │
│  top bar: layout lock · save · open list · …                  │
└───────────────────────────────────────────────────────────────┘
```

User actions (when unlocked):

| Action | Effect |
|--------|--------|
| Drag panel edge / header surface | Move panel; drop on **edge** → split, on **center/tab** → stack |
| Drag splitter | Change `SplitterNode.ratio` |
| Click stack tab | Change active panel in a `StackNode` |
| Lock (top bar) | Toggle rearrange mode |
| RMB lock | Presets / reset / host extras |

When locked, panels stay put; tabs and splitters still work for use, not for rearranging tabs into new cells the same way (tab click still switches).

---

## 2. Layout tree (`EditorLayoutNode`)

Three node kinds (serialized as maps with a `type` field):

### `PanelNode` — leaf

One registered panel id.

```json
{ "type": "panel", "id": "preview" }
```

### `StackNode` — tabs in one cell

Several panel ids share one rectangle; one is `active`.

```json
{
  "type": "stack",
  "ids": ["general", "emitter", "particle", "appearance"],
  "active": "general"
}
```

### `SplitterNode` — split cell

Two children and a ratio in `[0.05, 0.95]`.

| Field | Meaning |
|-------|---------|
| `dir: "v"` | **Vertical** split of width (`horizontal == false`): first | second side by side |
| `dir: "h"` | **Horizontal** split of height (`horizontal == true`): first above second |
| `ratio` | Fraction of the **first** child |

```json
{
  "type": "splitter",
  "dir": "v",
  "ratio": 0.22,
  "first": { "type": "stack", "ids": ["general", "…"], "active": "general" },
  "second": {
    "type": "splitter",
    "dir": "h",
    "ratio": 0.74,
    "first": { "type": "panel", "id": "preview" },
    "second": { "type": "panel", "id": "molang" }
  }
}
```

### Defaults

Built in `EditorLayoutUtils`:

- `defaultFilmLayout()` / `defaultFilmCameraLayout()` / `defaultFilmReplayLayout()`
- `defaultParticleLayout()`

Tree edits use pure helpers (`copyWithRemovedPanel`, `copyWithInsertSplitAt`, `copyWithInsertStackAt`, …). The dock never mutates nodes in place except **ratio** on existing `SplitterNode` instances during drag (those live in the source’s splitter list).

### Drop zones (runtime)

While dragging a panel, each cell exposes:

| Zone | Constant | Result |
|------|----------|--------|
| Left / right / top / bottom edge | `EDGE_*` | Insert a new splitter at 50% (`DROP_SPLIT_RATIO`) |
| Center (or tab strip) | `ZONE_CENTER` | Insert into that cell’s stack as a tab |
| Outside / no-op | `ZONE_NONE` | Ignore |

---

## 3. Persistence (`ILayoutSource` + `ValueEditorLayout`)

```java
public interface ILayoutSource
{
    BaseValue value();                 // settings value for BaseValue.edit batching
    EditorLayoutNode getRoot();
    void setRoot(EditorLayoutNode root);
    List<SplitterNode> getSplitters();           // read ratios
    List<SplitterNode> getSplittersForWrite();   // write ratios (may allocate)
    EditorLayoutNode getDefault();               // reset target
}
```

Today both film and particles store state on **`BBSSettings.editorLayoutSettings`** (`ValueEditorLayout`):

| API | Use |
|-----|-----|
| `getParticleLayoutRoot` / `setParticleLayoutRoot` | Particle dock |
| `getParticleSplitters` | Particle splitter list |
| `getFilmLayoutRoot(FilmEditor)` / `setFilmLayoutRoot` | Film (shared or per camera/replay) |
| `isFilmLayoutsSeparate` / `setFilmLayoutsSeparate` | Film dual-layout flag |

When you `setRoot`, the layout state rebuilds its **splitter list** by walking the tree (`EditorLayoutUtils.collectSplitters`). Dragging a handle writes `ratio` on those live `SplitterNode` objects and persists through `BaseValue.edit`.

**New editor:** either add a new root slot on `ValueEditorLayout`, or another `BaseValue` that implements the same shape and return it from `ILayoutSource.value()`.

---

## 4. Dock engine (`UIDockLayout`)

Fluent setup:

```java
UIDockLayout dock = new UIDockLayout()
    .source(layoutSource)
    .gate(() -> this.data != null)           // hide/disable dock content when false
    .ensure(this::ensureRequiredPanels)      // migrate old saves
    .onChanged(this::afterLayoutChanged)     // visibility / preview size, …
    .onSplitterDragEnd(this::onSplitterEnd)
    .addPanel("preview", previewEl, Icons.VIDEO_CAMERA, UIKeys.…)
    .addPanel("molang", molangEl, Icons.CODE, UIKeys.…);
// …
dock.mount();   // children + first setupFlex
editor.add(dock);
```

Important APIs:

| Method | When |
|--------|------|
| `mount()` | Once after all `addPanel` |
| `setupFlex(true)` / `relayout()` via coordinator | Resize, data load, layout switch |
| `refresh()` | After external root change (preset apply, separate-layout toggle) |
| `resetLayout()` | Write `getDefault()` then rebuild |
| `toggleLock()` / `isLocked()` | Rearrange mode |
| `activatePanel(id)` | Bring a tab forward in its stack |
| `isPanelActive(id)` | Is that id the active tab of its cell? |
| `cycleDockStackTab(±1)` | Ctrl+Tab under the cursor |

### Lock vs unlock

- **Locked (default):** no panel drag rearrange; normal use.
- **Unlocked:** full-cell drag handles appear; drop overlays show edge/center zones.

### Gate

`gate.get() == false` → dock treats the editor as empty (no film / no particle open). Particle/film set gate from “current data present” and call `relayout()` when data fills.

### Ensure

After load, missing required panel ids are spliced back in so every registered panel stays reachable. Default ensure append-splits to the right of the first found leaf. Film replaces this with `ensureFilmLayoutPanels` (specific edges/stacks for properties, replays list, clip editor, dopesheet).

---

## 5. Shared chrome (`UILayoutCoordinator`)

Wraps a `UIDockLayout` plus the top-bar lock control and presets/reset menu. Particle uses it **directly**; film wraps it in `FilmLayoutCoordinator`.

```java
this.layoutCoordinator = new UILayoutCoordinator(this, this.editor)
    .source(this.createLayoutSource())
    .gate(() -> this.data != null)
    .addPanel("general", this.wrapScroll(this.generalView), Icons.GEAR, UIKeys.…)
    .addPanel("preview", this.renderer, Icons.VIDEO_CAMERA, UIKeys.…)
    .presets(new UICopyPasteController(PresetManager.PARTICLE_LAYOUTS, "_CopyParticleLayout")
        .supplier(this::getLayoutPresetData)
        .consumer(this::applyLayoutFromPreset))
    .reset(() -> this.layoutCoordinator.resetLayout());

this.layoutCoordinator.mount();  // AFTER assigning the field (onChanged may re-enter)
```

Then wire chrome:

```java
this.topBarIcon(this.layoutCoordinator.getLayoutLock(), this.layoutCoordinator::getLockLabel);
this.setupTopBarActions(/* … */, this.layoutCoordinator.getLayoutLock(), this.saveIcon, …);

this.keys().register(Keys.FILM_CONTROLLER_CYCLE_TABS, () -> {
    if (this.layoutCoordinator.cycleDockStackTab(Window.isShiftPressed() ? -1 : 1))
        UIUtils.playClick();
}).category(…);
```

Presets:

- **Supplier** serializes `layoutCoordinator.getLayoutRoot().toData()` (optionally wrapped in a map key).
- **Consumer** does `applyLayoutRoot(EditorLayoutUtils.fromData(…))` or `refresh()` after writing settings.

Film presets go through `ValueEditorLayout.toFilmLayoutData` / `applyFilmLayoutData` so dual-layout state travels with the preset.

---

## 6. Host checklist (new editor)

### A. Content elements

Create every dockable `UIElement` **before** the coordinator. Give them stable string ids.

### B. Wrap scroll / column content

`UIDockLayout` calls `resetFlex()` on each docked panel. That **wipes** column/scroll `flex.post` on the **root** of the panel.

**Rule (particle `wrapScroll`):** dock a plain `UIElement` shell; put the real column/scroll as a full child:

```java
private UIElement wrapScroll(UIElement content)
{
    UIElement panel = new UIElement();

    content.full(panel);
    panel.add(content);

    return panel;
}
```

Do **not** register a bare `UIScrollView` / `column().vertical()` element as the dock panel root if it relies on its own flex layout.

### C. `ILayoutSource`

Implement get/set root, splitters, default, and `value()` pointing at the settings object you edit.

### D. Coordinator + mount

```java
this.layoutCoordinator = new UILayoutCoordinator(this, this.editor)
    .source(…)
    .gate(…)
    .addPanel(…)
    .presets(…)
    .reset(…);
this.layoutCoordinator.mount();
```

Store the coordinator **before** `mount()` if `onChanged` can call back into it.

### E. Lifecycle

| Event | Call |
|-------|------|
| Panel `resize()` | `layoutCoordinator.relayout()` |
| Data filled / cleared | enable lock, `relayout()` |
| Host `getSidebarWidthPx()` | Often `0` when the dock owns all space |

### F. Optional film-style extras

- Custom `ensure` for migrations  
- `onChanged` / `onSplitterDragEnd` for preview size or sub-editor visibility  
- `extraMenu` on the lock context menu  
- Dual roots (like camera vs replay) behind one `ILayoutSource` that reads the current mode  

---

## 7. Particle editor (simple path)

`UIParticleSchemePanel`:

1. Builds four section `UIScrollView`s + MoLang editor + 3D preview.
2. Registers six dock panels: `general`, `emitter`, `particle`, `appearance`, `molang`, `preview`.
3. `ILayoutSource` → `BBSSettings.editorLayoutSettings` particle root/splitters + `defaultParticleLayout()`.
4. Default tree: **stack of section tabs on top**, bottom **preview | molang**.
5. Gate: `data != null`.
6. Presets: `PresetManager.PARTICLE_LAYOUTS`.
7. No custom ensure (default “append missing panels” is enough).

Copy this pattern for most new editors.

---

## 8. Film editor (advanced path)

`UIFilmPanel` + `FilmLayoutCoordinator`:

1. Panels: `preview`, `clipEditor`, `dopesheet`, `replaysList`, `properties`.
2. **Two layout roots** (camera / replay) when “separate layouts” is on; one shared root otherwise. `ILayoutSource.getRoot()` follows `panel.getEditorState().isReplayMode()`.
3. Custom **ensure** inserts historical missing panels at fixed edges/stacks.
4. **onChanged** re-syncs which sub-editor chrome is visible; **onSplitterDragEnd** reapplies export/preview size.
5. Presets + separate-layouts toggle live on the lock menu (`extraMenu`).
6. `activatePanel("dopesheet")` / `"properties"` when the UI must show a buried tab.

Use this only when one host switches between mutually exclusive layout contexts.

---

## 9. Z-order and interaction layers

Inside `UIDockLayout.mount()` (simplified):

1. Surface renderable (panel backgrounds)
2. Panel elements (content)
3. Full-panel drag handles (only effective when unlocked)
4. Borders + drop highlight
5. Splitter handles (must sit **above** drag surfaces so resize still works when unlocked)
6. Stack tab bars (above drag surfaces so tabs stay clickable)

Do not re-parent docked panels into another container after mount; the dock owns them as direct children.

---

## 10. Common failures

| Symptom | Cause |
|---------|--------|
| Scroll/column content has zero height or wrong flex | Docked the content element itself; wrap in a plain shell |
| Missing panel after update | Saved tree lacks new id; add `ensure` or rely on default ensure |
| Layout jumps on film mode switch | Separate layouts off, or `getRoot()` not following current mode |
| Presets do nothing | Consumer does not `applyLayoutRoot` / `refresh` / `relayout` |
| Lock button NPE / wrong state on open | `mount()` before field assign while `onChanged` uses the field |
| Ctrl+Tab never moves | No `StackNode` under cursor, or key not registered |
| Sidebar still takes space | `getSidebarWidthPx()` not 0 / old fixed layout left in place |
| Splitter ratios reset every frame | Writing a new tree each frame instead of editing live splitter nodes |

---

## 11. Minimal skeleton

```java
// 1) content
UIElement preview = …;
UIElement tools = this.wrapScroll(…);

// 2) source
ILayoutSource source = new ILayoutSource() {
    public BaseValue value() { return BBSSettings.editorLayoutSettings; /* or own value */ }
    public EditorLayoutNode getRoot() { return …; }
    public void setRoot(EditorLayoutNode root) { …; }
    public List<SplitterNode> getSplitters() { return …; }
    public List<SplitterNode> getSplittersForWrite() { return …; }
    public EditorLayoutNode getDefault() { return EditorLayoutUtils.…; }
};

// 3) coordinator
this.layout = new UILayoutCoordinator(this, this.editor)
    .source(source)
    .gate(() -> this.data != null)
    .addPanel("preview", preview, Icons.VIDEO_CAMERA, UIKeys.…)
    .addPanel("tools", tools, Icons.GEAR, UIKeys.…)
    .presets(new UICopyPasteController(PresetManager.…, "_CopyMyLayout")
        .supplier(() -> { MapType m = new MapType(); m.put("layout", this.layout.getLayoutRoot().toData()); return m; })
        .consumer((data, x, y) -> this.layout.applyLayoutRoot(EditorLayoutUtils.fromData(data.get("layout")))))
    .reset(() -> this.layout.resetLayout());
this.layout.mount();

// 4) chrome + keys + resize/relayout as above
```

---

## 12. Where to copy from

| Need | Copy |
|------|------|
| Single layout, few panels, presets | `UIParticleSchemePanel` |
| Dual layout + ensure + extras | `FilmLayoutCoordinator` |
| Lock / presets chrome only | `UILayoutCoordinator` |
| Drop/split/stack math | `EditorLayoutNode` static helpers |
| Engine behaviour | `UIDockLayout` |

When in doubt: **register panels → wrap content shells → implement `ILayoutSource` → `UILayoutCoordinator` → `mount()` after field assign → `relayout()` on resize and data change.**
