package mchorse.bbs_mod.ui.film.clips.widgets;

import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValuePlacement;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.FilmBindings;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;

public class UIPlacement
{
    public UIAnchorGrid grid;
    public UITrackpad windowX;
    public UITrackpad windowY;
    public UITrackpad offsetX;
    public UITrackpad offsetY;
    public UITrackpad anchorX;
    public UITrackpad anchorY;
    public UITrackpad scaleX;
    public UITrackpad scaleY;
    public UITrackpad rotation;

    private final IUIClipsDelegate editor;
    private final ValuePlacement value;
    private final Placement defaultPlacement;

    public static boolean isChained()
    {
        return !Window.isShiftPressed();
    }

    public static Placement read(IUIClipsDelegate editor, ValuePlacement value)
    {
        return value.evaluateAt(UIFieldBinding.cursorTick(editor, value.offsetX)).copy();
    }

    public static void commit(IUIClipsDelegate editor, ValuePlacement value, Placement before, Placement after)
    {
        editor.editMultiple(value, (placement) -> BaseValue.edit(placement, (p) ->
        {
            set(editor, p.windowX, before.windowX, after.windowX);
            set(editor, p.windowY, before.windowY, after.windowY);
            set(editor, p.anchorX, before.anchorX, after.anchorX);
            set(editor, p.anchorY, before.anchorY, after.anchorY);
            set(editor, p.offsetX, before.offsetX, after.offsetX);
            set(editor, p.offsetY, before.offsetY, after.offsetY);
            set(editor, p.scaleX, before.scaleX, after.scaleX);
            set(editor, p.scaleY, before.scaleY, after.scaleY);
            set(editor, p.rotation, before.rotation, after.rotation);
        }));
    }

    private static void set(IUIClipsDelegate editor, ValueFloat value, float before, float after)
    {
        if (before != after)
        {
            UIFieldBinding.set(editor, value, after);
        }
    }

    public UIPlacement(IUIClipsDelegate editor, ValuePlacement value, Placement defaultPlacement)
    {
        this.editor = editor;
        this.value = value;
        this.defaultPlacement = defaultPlacement;

        this.grid = new UIAnchorGrid((x, y) ->
        {
            Placement before = read(this.editor, this.value);
            Placement after = before.copy();

            after.windowX = after.anchorX = x;
            after.windowY = after.anchorY = y;
            commit(this.editor, this.value, before, after);
        });
        this.grid.add(new UIRenderable((context) -> this.updateGrid()));
        this.grid.context((menu) -> menu.action(Icons.REFRESH, UIKeys.CAMERA_PANELS_PLACEMENT_RESET, this::reset));

        this.windowX = this.trackpad(value.windowX);
        this.windowY = this.trackpad(value.windowY);
        this.offsetX = this.trackpad(value.offsetX);
        this.offsetY = this.trackpad(value.offsetY);
        this.anchorX = this.trackpad(value.anchorX);
        this.anchorY = this.trackpad(value.anchorY);
        this.scaleX = this.trackpad(value.scaleX).limit(0);
        this.scaleY = this.trackpad(value.scaleY).limit(0);
        this.scaleX.callback = (v) -> this.setScale(v.floatValue(), true);
        this.scaleY.callback = (v) -> this.setScale(v.floatValue(), false);
        this.scaleX.tooltip(UIKeys.CAMERA_PANELS_PLACEMENT_SCALE_SHIFT, Direction.BOTTOM);
        this.scaleY.tooltip(UIKeys.CAMERA_PANELS_PLACEMENT_SCALE_SHIFT, Direction.BOTTOM);
        this.rotation = this.trackpad(value.rotation).degrees();
        this.rotation.tooltip(UIKeys.CAMERA_PANELS_PLACEMENT_ROTATION_HINT, Direction.BOTTOM);
    }

    private UITrackpad trackpad(ValueFloat property)
    {
        UITrackpad field = new UITrackpad().bind(FilmBindings.value(this.editor, property));

        field.context((menu) -> UIFieldBinding.actions(menu, this.editor, property));
        UIFieldBinding.insertTrackKey(field, this.editor, () -> property, (p) -> UIFieldBinding.addTrack(this.editor, p));

        return field;
    }

    private void setScale(float scale, boolean x)
    {
        Placement before = read(this.editor, this.value);
        Placement after = before.copy();

        if (x || isChained())
        {
            after.scaleX = scale;
        }

        if (!x || isChained())
        {
            after.scaleY = scale;
        }

        commit(this.editor, this.value, before, after);
    }

    private void reset()
    {
        commit(this.editor, this.value, read(this.editor, this.value), this.defaultPlacement);
    }

    public UIElement[] fields()
    {
        return new UIElement[] {
            this.grid,
            UI.label(UIKeys.CAMERA_PANELS_PLACEMENT_POSITION), UI.row(this.windowX, this.windowY),
            UI.label(UIKeys.CAMERA_PANELS_PLACEMENT_OFFSET), UI.row(this.offsetX, this.offsetY),
            UI.label(UIKeys.CAMERA_PANELS_PLACEMENT_ANCHOR), UI.row(this.anchorX, this.anchorY),
            UI.label(UIKeys.CAMERA_PANELS_PLACEMENT_SCALE), UI.row(this.scaleX, this.scaleY),
            UI.label(UIKeys.CAMERA_PANELS_PLACEMENT_ROTATION), this.rotation
        };
    }

    private void updateGrid()
    {
        Placement p = read(this.editor, this.value);
        boolean onGrid = p.windowX == p.anchorX && p.windowY == p.anchorY
            && p.windowX * 2F == (int) (p.windowX * 2F)
            && p.windowY * 2F == (int) (p.windowY * 2F)
            && p.windowX >= 0F && p.windowX <= 1F
            && p.windowY >= 0F && p.windowY <= 1F;

        this.grid.setValue(onGrid ? p.windowX : -1F, onGrid ? p.windowY : -1F);
    }
}
