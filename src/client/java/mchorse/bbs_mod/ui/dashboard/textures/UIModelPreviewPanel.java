package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class UIModelPreviewPanel extends UIElement
{
    public final UITexturePainter painter;
    public final UIModelPaintRenderer renderer;
    public final UIModelVisibilityList parts;
    private final ModelForm form = new ModelForm();
    private final Link textureLink = Link.create("bbs_mod:temp_model_preview_" + UUID.randomUUID());
    private final Map<String, String> materials = new HashMap<>();
    private final UIButton materialButton;
    private String material;
    private ModelInstance lastModel;

    public UIModelPreviewPanel(UITexturePainter painter)
    {
        this.painter = painter;
        this.renderer = new UIModelPaintRenderer(this);
        this.renderer.form = this.form;
        this.renderer.relative(this).y(24).w(1F, -164).h(1F, -24);
        this.parts = new UIModelVisibilityList(() ->
        {
            this.renderer.finishStroke();
            this.renderer.invalidate();
        });
        this.parts.relative(this).x(1F, -160).y(46).w(160).h(1F, -46);
        this.renderer.modelPass = this.parts;

        UIElement title = UI.label(UIKeys.TEXTURES_MODEL_PARTS);
        title.relative(this).x(1F, -156).y(29).w(136).h(12);

        UIIcon visibility = new UIIcon(() -> this.parts.hasHiddenParts() ? Icons.INVISIBLE : Icons.VISIBLE, (button) -> this.parts.toggleAll());
        visibility.relative(this).x(1F, -20).y(24).wh(18, 20);
        visibility.tooltip(() -> (this.parts.hasHiddenParts() ? UIKeys.TEXTURES_MODEL_SHOW_ALL : UIKeys.TEXTURES_MODEL_HIDE_ALL).get());

        this.materialButton = new UIButton(UIKeys.TEXTURES_MODEL_MATERIAL, (button) -> this.pickMaterial());
        this.materialButton.relative(this).x(4).y(2).w(0.5F, -20).h(20);

        UIIcon close = new UIIcon(Icons.CLOSE, (button) -> painter.closeModelPreview());
        close.relative(this).x(1F, -20).y(2).wh(18, 20);
        close.tooltip(UIKeys.TEXTURES_MODEL_CANVAS);

        this.add(this.renderer, this.materialButton, close, title, visibility, this.parts);
    }

    public String getModelId()
    {
        return this.form.model.get();
    }

    public boolean hasModel()
    {
        return !this.form.model.get().isEmpty();
    }

    public ModelInstance getModel()
    {
        return this.hasModel() ? BBSModClient.getModels().getModel(this.form.model.get()) : null;
    }

    public boolean isTargetMaterial(String material)
    {
        ModelInstance model = this.getModel();

        return model != null && (model.materials.size() <= 1 || this.material != null && this.material.equals(material));
    }

    public boolean canPaint()
    {
        ModelInstance model = this.getModel();

        return model != null && (model.materials.size() <= 1 || this.material != null && model.materials.contains(this.material));
    }

    public void setModel(String model, String material)
    {
        this.renderer.finishStroke();
        this.form.model.set(model);
        this.material = material == null ? this.materials.get(model) : material;
        this.updateMaterial();
        this.renderer.invalidate();
    }

    private void pickMaterial()
    {
        this.renderer.finishStroke();
        ModelInstance model = this.getModel();

        if (model == null || model.materials.size() <= 1)
        {
            return;
        }

        UISearchListContextMenu<String> menu = UISearchListContextMenu.strings(UIKeys.TEXTURES_MODEL_MATERIAL, false, model.materials, (material) ->
        {
            this.material = material;
            this.materials.put(this.form.model.get(), material);
            this.updateMaterial();
            this.renderer.invalidate();
        });
        menu.set(this.material);
        this.getContext().replaceContextMenu(menu);
    }

    private void updateMaterial()
    {
        ModelInstance model = this.getModel();

        if (this.lastModel != model)
        {
            this.parts.setModel(model);
        }

        this.lastModel = model;
        this.form.materialTextures.removeAll();
        this.form.texture.set(null);

        if (model != null && model.materials.size() <= 1)
        {
            this.form.texture.set(this.textureLink);
        }
        else if (model != null && this.material != null && model.materials.contains(this.material))
        {
            this.form.materialTextures.setLink(this.material, this.textureLink);
            this.materials.put(this.form.model.get(), this.material);
        }
        else
        {
            this.material = null;
        }

        this.materialButton.setVisible(model != null && model.materials.size() > 1);
        this.materialButton.setEnabled(model != null && model.materials.size() > 1);
        this.materialButton.label = this.material == null ? UIKeys.TEXTURES_MODEL_MATERIAL : IKey.constant(this.material);
    }

    public void updateTexture()
    {
        UITextureEditor editor = this.painter.getCurrentEditor();
        Texture texture = editor == null ? null : editor.getTemporaryTexture();

        if (texture == null)
        {
            BBSModClient.getTextures().textures.remove(this.textureLink);
        }
        else
        {
            BBSModClient.getTextures().textures.put(this.textureLink, texture);
        }
    }

    @Override
    public void render(UIContext context)
    {
        if (this.lastModel != this.getModel())
        {
            this.renderer.finishStroke();
            this.updateMaterial();
            this.renderer.invalidate();
        }

        this.updateTexture();
        super.render(context);
    }

    public void cleanUp()
    {
        this.renderer.cleanUp();
        BBSModClient.getTextures().textures.remove(this.textureLink);
    }
}
