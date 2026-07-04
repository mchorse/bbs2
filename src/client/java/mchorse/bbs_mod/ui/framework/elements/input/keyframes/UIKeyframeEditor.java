package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.settings.values.core.ValuePoseTree;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIPoseKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIPoseTransformKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UITransformKeyframeFactory;
import mchorse.bbs_mod.ui.utils.TransformSpace;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class UIKeyframeEditor extends UIElement
{
    public static final int[] COLORS = {Colors.RED, Colors.GREEN, Colors.BLUE, Colors.CYAN, Colors.MAGENTA, Colors.YELLOW, Colors.LIGHTEST_GRAY & 0xffffff, Colors.DEEP_PINK};

    /** Fixed top offset (px) for the parameters panel when target is set (space for drag icon). */
    private static final int EDIT_PANEL_TOP_OFFSET_PX = 20;

    public UIKeyframes view;
    public UIKeyframeFactory editor;

    private UIElement target;
    private Supplier<Integer> editPanelTopOffsetPx;
    private boolean timelineVisible = true;
    private boolean propertiesVisible = true;
    private boolean noFactory;

    public UIKeyframeEditor(Function<Consumer<Keyframe>, UIKeyframes> factory)
    {
        this.view = factory.apply(this::pickKeyframe);
        this.view.changed(() ->
        {
            if (this.editor != null)
            {
                this.editor.update();
            }
        });

        this.add(this.view.full(this).w(1F, -140));
    }

    public UIKeyframeEditor target(UIElement target)
    {
        this.target = target;

        this.view.resetFlex().full(this).w(1F);

        return this;
    }

    /**
     * Don't open the keyframe value (factory) panel when a keyframe is picked — for
     * hosts whose values are edited elsewhere (the film's dopesheet edits through the
     * unified properties panel); the timeline then takes the full width.
     */
    public UIKeyframeEditor noFactory()
    {
        this.noFactory = true;

        this.view.resetFlex().full(this).w(1F);

        return this;
    }

    /** Optional: supply top offset in px for the parameters panel (e.g. 0 when layout locked). */
    public UIKeyframeEditor editPanelTopOffset(Supplier<Integer> supplier)
    {
        this.editPanelTopOffsetPx = supplier;
        return this;
    }

    private int getEditPanelTopOffsetPx()
    {
        return this.editPanelTopOffsetPx != null ? this.editPanelTopOffsetPx.get() : EDIT_PANEL_TOP_OFFSET_PX;
    }

    private void pickKeyframe(Keyframe keyframe)
    {
        UIKeyframeFactory.saveScroll(this.editor);

        if (this.editor != null)
        {
            this.editor.removeFromParent();
            this.editor = null;
        }

        if (keyframe != null && !this.noFactory)
        {
            this.editor = UIKeyframeFactory.createPanel(keyframe, this.view);

            /* Value types without a registered panel simply get no editor */
            if (this.editor == null)
            {
                this.resize();

                return;
            }

            if (this.target != null)
            {
                int top = this.getEditPanelTopOffsetPx();
                this.editor.relative(this.target).x(0).y(0, top).w(1F).h(1F, -top);

                this.target.resize();
            }
            else
            {
                this.editor.relative(this).x(1F, -140).w(140).h(1F);
            }

            this.add(this.editor);
            this.editor.setVisible(this.propertiesVisible);
            this.resize();
        }

        this.resize();

        if (this.editor != null)
        {
            this.editor.restoreScroll();
        }
    }

    public void setTimelineVisible(boolean visible)
    {
        this.timelineVisible = visible;
        this.view.setVisible(visible);
    }

    public void setPropertiesVisible(boolean visible)
    {
        this.propertiesVisible = visible;

        if (this.editor != null)
        {
            this.editor.setVisible(visible);
        }
    }

    /** Re-applies edit panel position (e.g. after layout lock toggle). */
    public void refreshEditPanelOffset()
    {
        if (this.editor != null && this.target != null)
        {
            int top = this.getEditPanelTopOffsetPx();
            this.editor.relative(this.target).x(0).y(0, top).w(1F).h(1F, -top);
            this.target.resize();
            this.resize();
        }
    }

    public void setChannel(KeyframeChannel channel, int color)
    {
        this.view.removeAllSheets();
        this.view.addSheet(new UIKeyframeSheet(color, false, channel, null));

        this.pickKeyframe(null);
    }

    public void setClip(KeyframeClip clip)
    {
        this.view.removeAllSheets();

        for (int i = 0; i < clip.channels.length; i++)
        {
            KeyframeChannel channel = clip.channels[i];

            this.view.addSheet(new UIKeyframeSheet(COLORS[i], false, channel, null));
        }

        this.pickKeyframe(null);
    }

    public UIKeyframeSheet getSheet(Keyframe keyframe)
    {
        if (keyframe == null)
        {
            return null;
        }

        for (UIKeyframeSheet sheet : this.view.getGraph().getSheets())
        {
            if (sheet.channel == keyframe.getParent())
            {
                return sheet;
            }
        }

        return null;
    }

    public Pair<String, TransformSpace> getBone()
    {
        UIKeyframeFactory editor = this.editor;
        String bone = null;
        TransformSpace space = TransformSpace.PARENT;

        if (editor instanceof UIPoseKeyframeFactory pose)
        {
            UIKeyframeSheet sheet = this.getSheet(editor.getKeyframe());
            String currentFirst = pose.poseEditor.groups.list.getCurrentFirst();

            if (sheet != null)
            {
                String id = StringUtils.fileName(sheet.id);

                if (id.startsWith("pose"))
                {
                    int i = sheet.id.lastIndexOf('/');

                    bone = i >= 0 ? sheet.id.substring(0, i + 1) + currentFirst : currentFirst;
                    space = pose.poseEditor.transform.getSpace();
                }
            }
        }
        else if (editor instanceof UITransformKeyframeFactory transform)
        {
            UIKeyframeSheet sheet = this.getSheet(editor.getKeyframe());

            if (sheet != null)
            {
                String id = StringUtils.fileName(sheet.id);

                if (id.startsWith("transform"))
                {
                    int i = sheet.id.lastIndexOf('/');

                    bone = i >= 0 ? sheet.id.substring(0, i) : "";
                    space = transform.transform.getSpace();
                }
            }
        }
        else if (editor instanceof UIPoseTransformKeyframeFactory poseTransform)
        {
            String boneKey = this.getPoseBoneKey(this.getSheet(editor.getKeyframe()));

            if (boneKey != null)
            {
                bone = boneKey;
                space = poseTransform.transform.getSpace();
            }
        }

        if (bone != null)
        {
            return new Pair<>(bone, space);
        }

        return null;
    }

    /**
     * The matrix-cache key ({@code [formPath/]<bone>}) of a per-bone pose sheet.
     * Resolved from the backing property when it's a pose tree bone, with a
     * fallback on the sheet id's {@code [formPath/]pose/<bone>} shape for
     * sheets that carry no property (the animation state editor's bone tracks).
     */
    private String getPoseBoneKey(UIKeyframeSheet sheet)
    {
        if (sheet == null)
        {
            return null;
        }

        if (sheet.property != null && sheet.property.getParent() instanceof ValuePoseTree)
        {
            Form form = FormUtils.getForm(sheet.property);
            String path = form == null ? "" : FormUtils.getPath(form);

            return path.isEmpty() ? sheet.property.getId() : path + "/" + sheet.property.getId();
        }

        StateProperties.ParsedPath path = StateProperties.parseBoneKey(sheet.id);

        if (path != null)
        {
            return path.formPath().isEmpty() ? path.name() : path.formPath() + "/" + path.name();
        }

        return null;
    }

    /**
     * Whether the active editor is the form's "anchor" property track — the one
     * that re-parents the whole form to another replay's attachment and carries
     * a {@link mchorse.bbs_mod.utils.pose.Transform} offset the gizmo can edit.
     * The IK/pole/physics target tracks reuse the {@code Anchor} value type but
     * are created without a backing property, so the {@code property != null}
     * test excludes them; the {@code "anchor"} id keeps it to the root form's
     * track, whose placement {@link mchorse.bbs_mod.film.BaseFilmController}
     * resolves from the entity's own {@code form.anchor}.
     */
    public boolean isFormAnchorTrack()
    {
        if (!(this.editor instanceof UIAnchorKeyframeFactory))
        {
            return false;
        }

        UIKeyframeSheet sheet = this.getSheet(this.editor.getKeyframe());

        return sheet != null && sheet.property != null && "anchor".equals(sheet.id);
    }

    /** The shared transform space the anchor gizmo should be oriented in (mirrors {@link #getBone()}'s space). */
    public TransformSpace getAnchorSpace()
    {
        return this.editor instanceof UIAnchorKeyframeFactory factory
            ? factory.transform.getSpace()
            : TransformSpace.PARENT;
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        KeyframeState state = new KeyframeState();

        state.extra = data.getMap("extra");

        for (BaseType type : data.getList("selection"))
        {
            state.selected.add(DataStorageUtils.intListFromData(type));
        }

        this.view.applyState(state);
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        KeyframeState keyframeState = this.view.cacheState();
        ListType selection = new ListType();

        for (List<Integer> integers : keyframeState.selected)
        {
            selection.add(DataStorageUtils.intListToData(integers));
        }

        data.put("extra", keyframeState.extra);
        data.put("selection", selection);
    }
}
