package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValuePosition;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIPathPoints;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.bindings.IBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.context.UIInterpolationContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.InterpolationUtils;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class UIPathClip extends UIClip<PathClip>
{
    public UIPathPoints points;
    public UIButton interpPoint;
    public UIButton interpAngle;
    public UIElement point;
    public UIElement angle;

    public UIPathClip(PathClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);

        float progress = MathUtils.clamp((editor.getCursor() - clip.tick.get()) / (float) clip.duration.get(), 0F, 1F);

        this.points.setIndex(Math.round(progress * (clip.size() - 1)));
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.points = new UIPathPoints(this.clip, this.editor, this::pickPoint);
        this.points.h(20);

        this.interpPoint = new UIButton(UIKeys.CAMERA_PANELS_POINT, (b) -> this.getContext().replaceContextMenu(new UIInterpolationContextMenu(this.clip.interpolationPoint)));
        this.interpPoint.tooltip((IKey) () -> InterpolationUtils.getName(this.clip.interpolationPoint).get());
        this.interpAngle = new UIButton(UIKeys.CAMERA_PANELS_ANGLE, (b) -> this.getContext().replaceContextMenu(new UIInterpolationContextMenu(this.clip.interpolationAngle)));
        this.interpAngle.tooltip((IKey) () -> InterpolationUtils.getName(this.clip.interpolationAngle).get());

        UITrackpad x = this.component(UIKeys.GENERAL_X, (p) -> p.point.x, (p, v) -> p.point.x = v);
        UITrackpad y = this.component(UIKeys.GENERAL_Y, (p) -> p.point.y, (p, v) -> p.point.y = v);
        UITrackpad z = this.component(UIKeys.GENERAL_Z, (p) -> p.point.z, (p, v) -> p.point.z = v);
        UITrackpad yaw = this.component(UIKeys.CAMERA_PANELS_YAW, (p) -> (double) p.angle.yaw, (p, v) -> p.angle.yaw = v.floatValue());
        UITrackpad pitch = this.component(UIKeys.CAMERA_PANELS_PITCH, (p) -> (double) p.angle.pitch, (p, v) -> p.angle.pitch = v.floatValue());
        UITrackpad roll = this.component(UIKeys.CAMERA_PANELS_ROLL, (p) -> (double) p.angle.roll, (p, v) -> p.angle.roll = v.floatValue());
        UITrackpad fov = this.component(UIKeys.CAMERA_PANELS_FOV, (p) -> (double) p.angle.fov, (p, v) -> p.angle.fov = v.floatValue());

        this.point = this.section(UIKeys.CAMERA_PANELS_POSITION, x, y, z);
        this.angle = this.section(UIKeys.CAMERA_PANELS_ANGLE, yaw, pitch, roll, fov);
    }

    private UITrackpad component(IKey label, Function<Position, Double> read, BiConsumer<Position, Double> write)
    {
        UITrackpad field = new UITrackpad();

        field.tooltip(label);
        field.bind(new IBinding<Double>()
        {
            @Override
            public BaseValueBasic<?> resolve()
            {
                return UIPathClip.this.getPosition();
            }

            @Override
            public Double read()
            {
                return read.apply(UIPathClip.this.getPosition().get());
            }

            @Override
            public void commit(Double value)
            {
                ValuePosition position = UIPathClip.this.getPosition();

                if (position != null)
                {
                    Position changed = position.get().copy();

                    write.accept(changed, value);
                    position.set(changed);
                }
            }
        });

        return field;
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_PATH_POINTS, this.points, UI.row(this.interpPoint, this.interpAngle)));
        this.panels.add(this.point, this.angle);
        this.panels.context((menu) ->
        {
            this.clipboardActions(menu, UIKeys.CAMERA_PANELS_CONTEXT_COPY_POSITION, UIKeys.CAMERA_PANELS_CONTEXT_PASTE_POSITION, true, true);
            this.clipboardActions(menu, UIKeys.CAMERA_PANELS_CONTEXT_COPY_POINT, UIKeys.CAMERA_PANELS_CONTEXT_PASTE_POINT, true, false);
            this.clipboardActions(menu, UIKeys.CAMERA_PANELS_CONTEXT_COPY_ANGLE, UIKeys.CAMERA_PANELS_CONTEXT_PASTE_ANGLE, false, true);
        });
    }

    private void clipboardActions(ContextMenuManager menu, IKey copy, IKey paste, boolean point, boolean angle)
    {
        if (this.getPosition() == null)
        {
            return;
        }

        menu.action(Icons.COPY, copy, () ->
        {
            Position position = this.getPosition().get().copy();
            Map<String, Double> map = new LinkedHashMap<>();

            if (point && angle && this.editor.getFilm() != null)
            {
                position.point.add(this.editor.getFilm().relativeCoordinates.get());
            }

            if (point) UICameraUtils.copyPoint(map, position.point);
            if (angle) UICameraUtils.copyAngle(map, position.angle);

            Window.setClipboard(UICameraUtils.mapToString(map));
        });
        menu.action(Icons.PASTE, paste, () ->
        {
            Map<String, Double> map = UICameraUtils.stringToMap(Window.getClipboard());
            Point pastedPoint = UICameraUtils.createPoint(map);
            Angle pastedAngle = UICameraUtils.createAngle(map);

            if ((point && pastedPoint == null) || (angle && pastedAngle == null))
            {
                return;
            }

            Position position = this.getPosition().get().copy();

            if (point && angle && this.editor.getFilm() != null)
            {
                pastedPoint.subtract(this.editor.getFilm().relativeCoordinates.get());
            }

            if (point) position.point.set(pastedPoint);
            if (angle) position.angle.set(pastedAngle);

            this.getPosition().set(position);
        });
    }

    private ValuePosition getPosition()
    {
        int size = this.clip.size();

        return size == 0 ? null : this.clip.points.getList().get(MathUtils.clamp(this.points.index, 0, size - 1));
    }

    public void pickPoint(int index)
    {
        this.points.setIndex(index);
        this.editor.markLastUndoNoMerging();

        if (!Window.isCtrlPressed())
        {
            this.editor.setCursor(this.clip.tick.get() + this.clip.getTickForPoint(index));
            this.editor.setFlight(false);
        }
    }

    @Override
    public void editClip(Position position)
    {
        ValuePosition selected = this.getPosition();

        if (selected != null)
        {
            selected.set(position);
        }
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.points.setIndex(this.points.index);
    }
}
