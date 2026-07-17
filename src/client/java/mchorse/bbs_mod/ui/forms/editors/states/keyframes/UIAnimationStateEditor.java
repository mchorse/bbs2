package mchorse.bbs_mod.ui.forms.editors.states.keyframes;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.forms.states.StateProperties;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditorUtils;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.utils.UIDraggable;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The animation-state dope sheet: a bottom strip listing the active state's
 * property and bone tracks. Value editing is done in the form's own property
 * panels (which auto-key the state at the playhead via
 * {@link StateFormFieldBinding}); this strip is a pure timeline for selecting,
 * moving and baking keyframes.
 */
public class UIAnimationStateEditor extends UIElement
{
    public UIKeyframeEditor keyframeEditor;

    public UIFormEditor editor;

    private AnimationState state;

    public UIAnimationStateEditor(UIFormEditor editor)
    {
        this.editor = editor;

        /* Drag the strip's top edge to resize its height */
        UIDraggable draggable = new UIDraggable((context) ->
        {
            UIElement parent = this.getParent();
            float fy = -(context.mouseY - parent.area.ey()) / (float) parent.area.h;

            BBSSettings.editorLayoutSettings.setStateEditorSizeV(MathUtils.clamp(fy, 0.15F, 0.9F));
            this.editor.refreshStateLayout();
        });
        draggable.cursors(GLFW.GLFW_VRESIZE_CURSOR, GLFW.GLFW_VRESIZE_CURSOR);
        draggable.relative(this).x(0.5F).y(0F).w(40).h(6).anchor(0.5F, 0.5F);

        this.add(draggable);
    }

    @Override
    public void render(UIContext context)
    {
        this.area.render(context.batcher, BBSColors.a0());

        super.render(context);
    }

    public AnimationState getState()
    {
        return this.state;
    }

    public void setState(AnimationState state)
    {
        UIKeyframes lastEditor = null;

        if (this.keyframeEditor != null)
        {
            lastEditor = this.keyframeEditor.view;

            this.keyframeEditor.removeFromParent();
            this.keyframeEditor = null;
        }

        this.state = state;

        if (this.state == null)
        {
            return;
        }

        List<UIKeyframeSheet> sheets = new ArrayList<>();

        /* Form properties */
        Form lastForm = null;
        List<UIKeyframeSheet> formSheets = new ArrayList<>();

        for (String key : FormUtils.collectPropertyPaths(this.editor.form))
        {
            /* The whole-pose track is not editable in the timeline: individual bones
             * are keyed as their own tracks (see UIReplaysEditorUtils.addBoneTrackSheets),
             * and a model form's pose is a value tree rather than an animatable leaf. */
            if (StateProperties.isWholePoseKey(key))
            {
                continue;
            }

            BaseValueBasic formProperty = FormUtils.getProperty(this.editor.form, key);

            if (formProperty == null)
            {
                continue;
            }

            KeyframeChannel property = this.state.properties.getOrCreate(this.editor.form, key);

            if (property == null)
            {
                continue;
            }

            Form form = formProperty.getParent() instanceof Form f ? f : null;

            if (form != lastForm)
            {
                if (lastForm != null)
                {
                    this.flushForm(sheets, formSheets, lastForm);
                }

                lastForm = form;
            }

            UIKeyframeSheet sheet = new UIKeyframeSheet(UIReplaysEditor.getColor(key), false, property, formProperty);

            formSheets.add(sheet.icon(UIReplaysEditor.getIcon(key)));
        }

        if (lastForm != null)
        {
            this.flushForm(sheets, formSheets, lastForm);
        }

        sheets.removeIf((v) -> v.id.equals("anchor"));

        lastForm = null;

        for (UIKeyframeSheet sheet : sheets)
        {
            Form form = sheet.property == null ? null : FormUtils.getForm(sheet.property);

            if (!Objects.equals(lastForm, form))
            {
                sheet.separator = true;
            }

            lastForm = form;
        }

        if (!sheets.isEmpty())
        {
            this.keyframeEditor = new UIKeyframeEditor((consumer) -> new UIAnimationStateKeyframes(this.editor, consumer));
            this.keyframeEditor.full(this);
            this.keyframeEditor.setUndoId("form_animation_state_keyframe_editor");

            /* Reset */
            if (lastEditor != null)
            {
                this.keyframeEditor.view.copyViewport(lastEditor);
            }

            this.keyframeEditor.view.duration(() -> this.state.duration.get());

            for (UIKeyframeSheet sheet : sheets)
            {
                this.keyframeEditor.view.addSheet(sheet);
            }

            this.add(this.keyframeEditor);
        }

        this.resize();

        if (this.keyframeEditor != null && lastEditor == null)
        {
            this.keyframeEditor.view.resetView();
        }
    }

    private void flushForm(List<UIKeyframeSheet> sheets, List<UIKeyframeSheet> formSheets, Form form)
    {
        sheets.addAll(formSheets);
        formSheets.clear();

        if (form instanceof ModelForm modelForm)
        {
            UIReplaysEditorUtils.addBoneTrackSheets(modelForm, this.state.properties, sheets);
        }
    }
}
