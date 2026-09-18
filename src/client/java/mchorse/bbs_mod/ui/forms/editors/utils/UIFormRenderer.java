package mchorse.bbs_mod.ui.forms.editors.utils;

import mchorse.bbs_mod.cubic.render.IModelRenderPass;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;

public class UIFormRenderer extends UIModelRenderer
{
    public Form form;
    public IModelRenderPass modelPass;

    protected float getTransition(UIContext context)
    {
        return context.getTransition();
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        FormRenderingContext formContext = new FormRenderingContext().set(FormRenderType.PREVIEW, this.entity, context.batcher.getContext().getMatrices(), LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, this.getTransition(context)).camera(this.camera).modelRenderer().modelPass(this.modelPass);

        FormUtilsClient.render(this.form, formContext);
    }
}
