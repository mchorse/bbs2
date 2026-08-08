# Gizmo setup: stencil picking and Jacobians

How to host the interactive 3D gizmo in a new BBS UI viewport so **handles pick correctly** and **translate / rotate drags match what the user sees**.

Primary references in the tree:

| Host | Role |
|------|------|
| `ui/model_blocks/UIModelBlockPanel` | World gizmo; UI-pass stencil (`renderStencilInterface`) |
| `ui/forms/editors/utils/UIPickableFormRenderer` + `UIFormEditor` | Embedded form preview; world-stack stencil (`renderStencil`) |
| `ui/model_editor/UIModelEditorRenderer` | Model editor; bones + handles in one pick buffer; cubic Jacobians |

Core types:

| Type | Role |
|------|------|
| `Gizmo` (`Gizmo.INSTANCE`) | Singleton visual + handle stencil IDs + drag state |
| `GizmoViewport` | Contract a host implements for interaction |
| `GizmoInteraction` | Mouse: handles first, sphere last; sphere hover; UI-pass draw helpers |
| `GizmoDrag` | Camera/viewport snapshot + **translate Jacobian** + **rotate axes** |
| `StencilFormFramebuffer` | Off-screen pick buffer + `glReadPixels` under the cursor |
| `StencilMap` | ID → `(Form, bone)` map; reserves gizmo handle IDs first |

---

## 1. Mental model

Three things must share **one coordinate frame for one frame**:

1. **Visual** — where the handles are drawn.
2. **Stencil** — where those same handles (and optional bones/forms) are painted as flat IDs.
3. **Drag** — rays and Jacobians built from the same camera, viewport area, and gizmo origin.

If any of those drift (wrong area, wrong projection, origin not captured, sampler not the real render path), picking mis-hits or the cursor fights the axes.

```
                    ┌─────────────────────────────┐
  3D / model pass   │  pose object                │
                    │  capture camera + origin    │
                    │  Gizmo.captureVisual(stack) │  ──► lastRenderMatrix
                    └──────────────┬──────────────┘
                                   │
  UI pass (every frame)            ▼
                    ┌─────────────────────────────┐
                    │  StencilMap.setup()         │  IDs 1..STENCIL_MAX = handles
                    │  bind pick FBO, clear       │  IDs > STENCIL_MAX = forms/bones
                    │  draw pickables + handles   │
                    │  pick pixel under mouse     │
                    │  unbind → indexMap copy     │
                    └──────────────┬──────────────┘
                                   │
                    ┌──────────────▼──────────────┐
                    │  GizmoInteraction           │
                    │  render visual (optional)   │
                    │  update sphere hover        │
                    │  mouse: handles → scene →   │
                    │         sphere              │
                    └──────────────┬──────────────┘
                                   │ on handle / trackball down
                    ┌──────────────▼──────────────┐
                    │  buildGizmoDrag()           │
                    │  Jacobian + rotate axes     │
                    │  Gizmo.start(...)           │
                    └─────────────────────────────┘
```

---

## 2. Implement `GizmoViewport`

```java
public interface GizmoViewport
{
    StencilFormFramebuffer getGizmoStencil();
    Matrix4f getGizmoProjection();   // projection used when the gizmo was captured
    Area getGizmoArea();             // UI pixels the gizmo is projected into
    boolean startGizmo(UIContext context, int stencilIndex);
    void pickGizmoForm(UIContext context, Form form, String bone);
}
```

Own, on the host (panel or renderer):

```java
private final StencilFormFramebuffer gizmoStencil = new StencilFormFramebuffer();
private final StencilMap gizmoStencilMap = new StencilMap();
private final GizmoInteraction gizmo = new GizmoInteraction(this);
private final Matrix4f gizmoProjection = new Matrix4f();
// camera: either UIModelRenderer.camera or a dedicated Camera copy
```

### `getGizmoArea()` — match the actual draw surface

| Host | Area |
|------|------|
| Form / model editor preview | `this.area` (the 3D widget) |
| Model block in world | **Full menu viewport** (`context.menu.viewport`), not the panel area |

The dashboard panel is shorter than the world framebuffer (taskbar). If you pass the panel `area` while drawing the gizmo full-screen, trackball hover and rays shift by a constant ~20px.

### `startGizmo`

Typical body:

```java
@Override
public boolean startGizmo(UIContext context, int stencilIndex)
{
    UIGizmoTransformEditor transform = /* the editor being edited */;
    GizmoDrag drag = this.buildGizmoDrag(/* ... */);

    if (transform == null || drag == null)
    {
        return false;
    }

    return Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, transform, drag);
}
```

Call `transform.prepareEditStart()` first when the editor retargets onto a keyframe or proxy (form state editor, film-style animated properties). Axis/Jacobian sampling must perturb the **same object** the drag will write.

### `pickGizmoForm`

Used when the user presses on a form/bone **inside** the trackball disc and releases without dragging (deferred bone-vs-sphere pick). No-op if this host never draws forms into the stencil (model block handles-only).

---

## 3. Capture origin and camera (before the UI pick pass)

Every frame the gizmo is visible, the host must leave `Gizmo` with a valid **`lastRenderMatrix`** (model-view at the gizmo origin) and a matching **projection** (and camera view/position for `GizmoDrag`).

### Path A — same stack as the 3D draw (form editor)

In the model render, push the origin matrix, then:

```java
Gizmo.INSTANCE.setViewportScale(context.menu.height / (float) this.area.h);
// visual
Gizmo.INSTANCE.render(stack);           // also captures lastRenderMatrix
// later in pick FBO, same origin:
Gizmo.INSTANCE.renderStencil(stack, stencilMap);
```

`UIPickableFormRenderer` multiplies `stripScale(getOrigin(transition))` onto the stack for both visual and stencil so GLOBAL/LOCAL matches the UI toggle.

### Path B — world or separate UI visual (model block, model editor)

In the 3D pass, only capture:

```java
// camera snapshot for this frame
gizmoProjection.set(/* projection used to draw the scene */);
camera.projection.set(gizmoProjection);
camera.view.set(/* view matrix of that pass */);
camera.position.set(/* camera world position */);

stack.push();
// translate/rotate to gizmo origin in the same space as the scene
Gizmo.INSTANCE.captureVisual(stack);
stack.pop();
```

In the UI pass:

```java
gizmo.renderGizmo(context);  // Gizmo.renderInterface — uses lastRenderMatrix + projection + area
// and for picking:
Gizmo.INSTANCE.renderStencilInterface(context, gizmoProjection, getGizmoArea(), stencilMap);
```

**Rule:** `captureVisual` / `render` / `renderStencil` must run with the stack already at the gizmo origin. Do not capture at the world origin and hope the drag fixes it.

### Viewport scale

For non-fullscreen previews, call before **both** visual and stencil:

```java
Gizmo.INSTANCE.setViewportScale(context.menu.height / (float) area.h);
```

`renderStencilInterface` / `renderInterface` set this themselves from `area`. Path A must set it explicitly so handle size matches between draw and pick.

### Hide / gate

- `BBSSettings.gizmos` — master switch (`Gizmo` respects it for draw/stencil).
- `UIBaseMenu.isHideGizmoHeld()` — temporary hide; skip gizmo stencil so handles are not clickable while hidden; form/bone picking may stay on.
- `UIBaseMenu.shouldRenderAxes()` — F8-style axes visibility for the visual (form editor).

---

## 4. Stencil pick pass (every interactive frame)

### 4.1 Reserve IDs

```java
gizmoStencilMap.setup();
// seeds indexMap for every Gizmo.Handle (ids 1 .. Gizmo.STENCIL_MAX)
// objectIndex starts at STENCIL_MAX + 1 for forms / bones
```

Never reuse handle IDs for bones. `StencilMap.setup()` is the source of truth.

### 4.2 Bind and draw

```java
gizmoStencil.setup(Link.bbs("stencil_your_host_id"));  // once
// resize: GUI area * scale, or full window pixels for full-screen hosts
context.batcher.flush();   // important: do not dump UI quads into the pick FBO
gizmoStencil.apply();      // bind + clear

// 1) optional: forms / bones / cubes with the picker shader
// 2) gizmo handles:
//    Path A: Gizmo.INSTANCE.renderStencil(stack, map);
//    Path B: Gizmo.INSTANCE.renderStencilInterface(context, projection, area, map);

// pick under cursor
// GUI widget (form editor):
gizmoStencil.pickGUI(context, area);
// full window (model block / model editor):
gizmoStencil.pick((int) mc.mouse.getX(), (int) (windowH - mc.mouse.getY()));

gizmoStencil.unbind(gizmoStencilMap);  // copies map into framebuffer's indexMap
mc.getFramebuffer().beginWrite(true);
```

When the cursor is outside the interactive region, call `gizmoStencil.clearPicking()` instead of leaving a stale index.

### 4.3 Hover highlight (optional but standard)

After the main UI draw, blit the pick color texture through `BBSShaders.getPickerPreviewProgram()` with uniform `Target` = picked index and `HighlightColor` from `BBSSettings.stencilHighlightColor`. See `UIPickableFormRenderer.render`, `UIModelBlockPanel.renderGizmoHover`, `UIModelEditorRenderer.renderGizmoHover`.

Trackball sphere is **not** in the pick stencil (would fight bone IDs). Use `GizmoInteraction.renderSphereHighlight` for its hover look.

---

## 5. Mouse wiring

### Simple host (no competing picks under the sphere)

```java
// click
if (gizmo.mouseClicked(context)) return true;  // handles then sphere
// ... your bone/form pick from stencil ...

// release
if (gizmo.mouseReleased(context)) return true;

// leave / disable
gizmo.stop();
```

Form editor: `UIFormEditor.clickViewport` → `gizmo.mouseClicked` then form pick from the same stencil.

### Host with things under the sphere disc

Priority must be:

1. **`mouseClickedHandle`** — gizmo move/scale/rotate handles (`STENCIL_X` … `STENCIL_MAX`).
2. **Your picks** — actors, model blocks, bones, cubes, … — **only when the sphere is not hovered**.
3. **`mouseClickedSphere`** — trackball / deferred bone-vs-sphere.

The trackball is **not** in the pick stencil (screen-space disc). Gate scene picks with `gizmo.isSphereHovered()`:

```java
if (gizmo.mouseClickedHandle(context)) return true;

boolean sphereHovered = canShowGizmo && gizmo.isSphereHovered();

if (!sphereHovered && /* your bone / block / actor pick */) return true;

return canShowGizmo && gizmo.mouseClickedSphere(context);
```

Without that gate, anything under the gizmo (almost always the selected object) steals the press and the trackball never starts. Model block, model editor, and the gizmo debug sandbox (`UIGizmoDebugRenderer`) all use this split.

**Deferred pick under the disc:** `mouseClickedSphere` does not start the trackball immediately when a non-handle scene pick sits under the cursor. Drag past a few pixels → trackball; clean release → `pickGizmoForm`. Scene picks may use a null `Form` (e.g. debug blocks as `Pair(null, index)`); pending state is not keyed on form alone.

Per-frame after the pick buffer is fresh and the visual is drawn (or at least after `captureVisual`):

```java
gizmo.renderGizmo(context);   // path B UI visual; path A often draws in 3D instead
gizmo.update(context);        // promote deferred pick → trackball; sphere hover
// ... hover blit ...
gizmo.renderSphereHighlight(context);
```

---

## 6. `GizmoDrag` and Jacobians

### 6.1 Base snapshot

Always start from the rendered gizmo when possible:

```java
GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, viewportArea);
if (drag == null)
{
    return null; // gizmo not captured this frame
}
```

This fills:

- `projection`, `view`, `cameraOrigin`, viewport rect  
- `gizmoOrigin` from `lastRenderMatrix`  
- `gizmoWorldAxes` (visible handle directions)  
- default `rotateAxes` = those axes  

Then **override** Jacobian and rotate axes for your object.

### 6.2 Translate Jacobian

`translateJacobian` maps **one unit of `Transform.translate`** → **world-space displacement of the gizmo origin**.

Default is identity: one local unit = one world unit (model blocks, many root transforms).

For anything else, sample numerically:

```java
drag.setJacobian(GizmoDrag.computeTranslateJacobian(
    transformBeingEdited,
    () -> /* world position of the gizmo origin with CURRENT transform.translate */
));
```

`computeTranslateJacobian`:

1. Saves `transform.translate`.
2. Sets it to `0`, samples origin.
3. Sets unit X / Y / Z, samples each, builds columns as `sample − origin`.
4. Restores translate.

**Sampler rules:**

- Must run the **same pipeline** that places the object on screen (matrix walk, /16, parent chain, equipment frame, …).
- Must read the **same** `Transform` instance the gizmo edits (or a runtime pointer that already points at it — see form state mode).
- Must return the gizmo **origin** (pivot), not a random attachment point. If translate does not move the sample, columns collapse and drag freezes or skews.

Examples:

| Host | Edited value | Sampler idea |
|------|--------------|--------------|
| Model block | block `Transform.translate` | `blockPos + (0.5,0,0.5) + translate` |
| Form bone | bone/root transform | translation of `getOrigin(transition)` after matrix walk |
| Cubic group | `group.initial` (model units) | pivot after re-walk; scale ≈ 1/16 falls out of the samples |
| Cube pivot | proxy `translate` in model units | `worldGroup * (translate / 16)` |
| Armor slot | slot `translate` in blocks | equipment frame × translate (**no** /16) |

### 6.3 Rotate axes

Euler components of `transform.rotate` are **not** world axes once the object is rotated (composition `Rz·Ry·Rx·…`). Cubic models also post-multiply `Ry(180°)`, which flips bone-local X/Z vs the drawn arrows.

Always recover axes with:

```java
drag.setRotateAxes(GizmoDrag.computeRotateAxes(
    transformBeingEdited,
    () -> MatrixStackUtils.stripScale(/* full rotation-bearing matrix */)
));
```

`computeRotateAxes` perturbs **on top of the current pose** (not from identity), then extracts the world axis of each component from the relative rotation. That matches what the renderer does for a non-zero rest pose.

**Sampler rules:**

- Return the matrix that **includes rotation** of the edited bone/object.
- Prefer a dedicated `getOriginMatrix` / local pose path. Do **not** pass a GLOBAL/position-only origin that strips rotation — sampling then collapses to identity and cubic X/Z flip “randomly”.
- Call `stripScale` so pure scale does not pollute the 3×3.

Form editor pattern:

```java
// placement / Jacobian position — respects LOCAL vs GLOBAL UI
Matrix4f getOrigin(float transition);

// axis sampling only — always rotation-bearing
Matrix4f getOriginMatrix(float transition);
```

### 6.4 When sampling edits a different store (keyframes / state)

If the preview draws from a **runtime** pose while the UI writes a **keyframe**, point the runtime at the object you perturb **before** sampling (form editor state mode, film-style bindings):

```java
if (animated)
{
    property.setRuntimeValue(transform.getTransform());
}
// then computeTranslateJacobian / computeRotateAxes
```

And restore transient state after the frame (`postFormRender` / unapply) so samples do not accumulate.

`prepareEditStart()` on the transform editor before start/sample avoids empty channels producing identity axes.

### 6.5 Hotkeys and space toggles

`UIGizmoTransformEditor.hotkeyDrag(this::buildGizmoDrag)` should call the **same** builder as click-drag. Rebuild Jacobians when LOCAL/PARENT/WORLD changes; do not reuse a drag baked in the previous space.

For element gizmos, if a hotkey forces WORLD before the next capture, **rebuild world axes from the current space**, not only from `fromRenderedGizmo` (one-frame stale orientation). Model editor’s `buildElementGizmoDrag` documents this.

---

## 7. Minimal checklist for a new host

1. **Fields:** `StencilFormFramebuffer`, `StencilMap`, `GizmoInteraction`, projection (and camera if not inherited).
2. **Implement** `GizmoViewport` with correct `getGizmoArea()` and `startGizmo` / `pickGizmoForm`.
3. **Each frame (visible):** capture camera + `captureVisual` or `render` at origin.
4. **Each frame (interactive):** `stencilMap.setup()` → bind FBO → draw pickables → draw gizmo stencil → pick → unbind → restore main FBO.
5. **Mouse:** handles → your picks → sphere; `mouseReleased`; `stop()` on leave.
6. **`buildGizmoDrag`:** `fromRenderedGizmo` + `computeTranslateJacobian` + `computeRotateAxes` on the real edited `Transform` and real render samples.
7. **Gates:** gizmos setting, hide-gizmo key, optional F8 axes.
8. **Test:** translate along each handle at non-identity parent rotation; rotate each ring on a posed bone; cubic model X/Z; LOCAL vs GLOBAL; scale of drag ≈ on-screen motion.

---

## 8. Common failures

| Symptom | Likely cause |
|---------|----------------|
| Handles visible but not clickable | Stencil not drawn, wrong FBO size, hide-gizmo held, `setup()` not called, pick coords wrong (Y flip / GUI scale) |
| Click selects bone instead of handle | Form IDs overlap handle range — call `StencilMap.setup()` so forms start after `STENCIL_MAX` |
| Hover highlight offset | `getGizmoArea()` / projection / viewport scale mismatch between visual and stencil |
| Translate drags wrong direction or scale | Jacobian sampler not the render path; forgot /16 or parent frame; sampling wrong transform instance |
| Rotate ring drags opposite or swapped | Missing `computeRotateAxes`; sampling GLOBAL origin without rotation; cubic `Ry(180°)` not in the matrix sampler |
| Works at identity, breaks when posed | Rotate axes sampled from zero pose instead of current; or Jacobian origin not the true pivot |
| Sphere always wins / never wins | Call order: handles first, sphere last; competing picks in the middle |
| Sphere disc never starts trackball | Scene pick on press without `!isSphereHovered()` gate (object under gizmo steals click); or `mouseClickedSphere` only (forgot sphere is not stencil-picked) |
| First drag frame jumps | `fromRenderedGizmo` null (no capture yet); or `prepareEditStart` / runtime retarget missing |

---

## 9. Stencil ID ranges (quick reference)

| IDs | Meaning |
|-----|---------|
| `0` | Nothing picked |
| `1` … `Gizmo.STENCIL_MAX` (`STENCIL_SCREEN` = 18) | Gizmo handles (move / scale / rotate / trackball / view / screen cube) |
| `STENCIL_MAX + 1` … | Forms, bones, cubes, … via `StencilMap.addPicking` |

Handle metadata is seeded in `StencilMap.setup()` as `Pair(null, handleName)`. Form picks return `Pair(form, boneName)`.

---

## 10. Where to copy from

| Need | Copy |
|------|------|
| Full-screen world gizmo + UI stencil | `UIModelBlockPanel` (`renderGizmo`, `renderGizmoStencilInterface`, `buildGizmoDrag`, click split) |
| Embedded preview + form pick + gizmo in one FBO | `UIPickableFormRenderer` + `UIFormEditor.buildGizmoDrag` / `startGizmo` |
| Cubic bones, pivots, armor slots, Jacobians | `UIModelEditorRenderer` (`captureGizmo`, `renderPickingStencil`, `buildGizmoDrag` and variants) |
| Interaction only | `GizmoInteraction` |
| Math only | `GizmoDrag.computeTranslateJacobian`, `computeRotateAxes` |

When in doubt: **same origin matrix for capture, visual, and stencil; same `Transform` for edit and finite-difference samples; rotation-bearing matrix for rotate axes.**
