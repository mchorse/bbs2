package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIModelPoseEditor;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIListOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.shapes.UIShapeKeys;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Color;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class UIModelFormPanel extends UIFormPanel<ModelForm>
{
    public UIColor color;
    public UIModelPoseEditor poseEditor;
    public UIShapeKeys shapeKeys;
    public UISection shapeKeysSection;

    public UIIcon pickModel;
    public UIIcon pick;

    public UIModelFormPanel(UIForm editor)
    {
        super(editor);

        this.pickModel = new UIIcon(Icons.POSE, (b) ->
        {
            UIListOverlayPanel list = new UIListOverlayPanel(UIKeys.FORMS_EDITOR_MODEL_MODELS, (l) ->
            {
                this.setValue(this.form.model, l);

                if (Window.isCtrlPressed())
                {
                    ModelInstance model = this.getModel();

                    if (model != null)
                    {
                        this.setValue(this.form.texture, model.getTexture());
                    }
                }

                this.editor.startEdit(this.form);
            });

            list.addValues(BBSModClient.getModels().getAvailableKeys());
            list.list.list.sort();
            list.setValue(this.getValue(this.form.model));

            UIOverlay.addOverlay(this.getContext(), list);
        });
        this.pickModel.tooltip(UIKeys.FORMS_EDITOR_MODEL_PICK_MODEL);
        this.pickModel.h(UIConstants.CONTROL_HEIGHT);
        this.decorateAnimatable(this.pickModel, () -> this.form.model);
        this.color = new UIColor((c) -> this.setValue(this.form.color, new Color().set(c))).withAlpha();
        this.color.direction(Direction.LEFT);
        this.animate(this.color, () -> this.form.color);
        this.poseEditor = new UIModelPoseEditor(this::getFieldBinding);
        this.poseEditor.groups.list.expandUntil(this.poseEditor);
        this.shapeKeys = new UIShapeKeys((keys) -> this.setValue(this.form.shapeKeys, keys));
        this.shapeKeys.title.removeFromParent();
        this.animate(this.shapeKeys, () -> this.form.shapeKeys, () -> this.shapeKeys.value.isDragging() || this.shapeKeys.value.textbox.isFocused(), this.shapeKeys::setShapeKeys);
        this.shapeKeysSection = new UISection(UIKeys.SHAPE_KEYS_TITLE);
        this.shapeKeysSection.fields.add(this.shapeKeys);
        this.shapeKeysSection.setExpanded(false);
        this.shapeKeysSection.rememberAs("form_model_shape_keys");
        this.pick = new UIIcon(Icons.MATERIAL, (b) ->
        {
            ModelInstance model = this.getModel();
            List<String> materials = model == null ? Collections.emptyList() : model.materials;

            /* At most one material (a single global texture, e.g. cubic, or one unambiguous material):
             * pick the form's default texture. Multiple: choose which material to pick - the form's
             * "Default" texture is ambiguous then, so it isn't offered. */
            if (materials.size() <= 1)
            {
                this.openTexturePicker(null);
            }
            else
            {
                this.getContext().replaceContextMenu((menu) ->
                {
                    for (String material : materials)
                    {
                        menu.action(Icons.MATERIAL, IKey.constant(material), () -> this.openTexturePicker(material));
                    }
                });
            }
        });
        this.pick.tooltip(UIKeys.FORMS_EDITOR_MODEL_PICK_TEXTURE);
        this.pick.h(UIConstants.CONTROL_HEIGHT);
        /* Right-click manages the default texture's keyframe track (film host only) */
        this.decorateAnimatable(this.pick, () -> this.form.texture);

        this.options.add(UI.row(this.pickModel, this.pick, this.color), this.poseEditor);
    }

    private ModelInstance getModel()
    {
        return BBSModClient.getModels().getModel(this.getValue(this.form.model));
    }

    /**
     * Open the texture picker for either the form's default texture ({@code material == null}) or a
     * specific material's static texture. The picker starts at the texture currently in effect, so it
     * opens beside it rather than at the root.
     */
    private void openTexturePicker(String material)
    {
        ModelInstance model = this.getModel();
        Link link;
        Consumer<Link> callback;

        if (material == null)
        {
            link = this.getValue(this.form.texture);

            if (model != null && link == null)
            {
                link = model.getTexture();
            }

            /* Route through the binding so the pick auto-keys at the playhead when
             * the texture is animated, and falls back to a plain static set otherwise */
            callback = (l) -> this.setValue(this.form.texture, l);
        }
        else
        {
            ValueLink texture = this.form.materialTextures.getTexture(material);

            link = texture == null ? null : this.getValue(texture);

            if (link == null && model != null)
            {
                Link fallback = this.getValue(this.form.texture);

                link = model.getMaterialTexture(material, fallback == null ? model.getTexture() : fallback);
            }

            callback = (l) ->
            {
                ValueLink leaf = this.form.materialTextures.getTexture(material);

                /* Auto-key the animated material texture; otherwise keep the static
                 * set (which also prunes an emptied, trackless material leaf) */
                if (leaf != null && this.isAnimated(leaf))
                {
                    this.setValue(leaf, l);
                }
                else
                {
                    this.form.materialTextures.setLink(material, l);
                }
            };
        }

        UITexturePicker picker = UITexturePicker.open(this.getContext(), link, callback);

        String modelId = this.getValue(this.form.model);

        if (picker != null && modelId != null && !modelId.isEmpty())
        {
            picker.withModelPreview(modelId);
        }
    }

    private void pickGroup(String group)
    {
        this.poseEditor.selectBone(group);
    }

    @Override
    public void startEdit(ModelForm form)
    {
        super.startEdit(form);

        ModelInstance model = this.getModel();

        this.poseEditor.setPoseTree(form.pose);
        this.poseEditor.setPose(form.pose.buildStaticPose(), model == null ? this.getValue(this.form.model) : model.getPoseGroup());
        this.poseEditor.fillGroups(model == null ? null : model.model, model == null ? null : model.getFlippedParts(), true, model == null ? null : model.config.bones);

        Set<String> modelShapeKeys = model == null ? Collections.emptySet() : model.model.getShapeKeys();

        /* The section is only worth showing when the model actually exposes shape keys */
        this.shapeKeysSection.removeFromParent();

        if (!modelShapeKeys.isEmpty())
        {
            this.options.add(this.shapeKeysSection);
            this.shapeKeys.setShapeKeys(model.getPoseGroup(), modelShapeKeys, this.getValue(this.form.shapeKeys));
        }

        this.options.resize();
    }

    @Override
    public void pickBone(String bone)
    {
        super.pickBone(bone);

        this.pickGroup(bone);
    }
}
