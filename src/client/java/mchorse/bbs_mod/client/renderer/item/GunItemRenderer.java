package mchorse.bbs_mod.client.renderer.item;

import mchorse.bbs_mod.client.WorldCamera;
import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.graphics.DepthState;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.items.GunProperties;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.model_blocks.UIModelBlockEditorMenu;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import mchorse.bbs_mod.graphics.OverlayTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import mchorse.bbs_mod.graphics.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class GunItemRenderer extends TileEntityItemStackRenderer
{
    private Map<ItemStack, Item> map = new HashMap<>();

    public void update()
    {
        Iterator<Item> it = this.map.values().iterator();

        while (it.hasNext())
        {
            Item item = it.next();

            if (item.expiration <= 0)
            {
                it.remove();
            }

            item.expiration -= 1;
            item.properties.update(item.formEntity);
            item.formEntity.update();
        }
    }

    @Override
    public void renderByItem(ItemStack stack, float partialTicks)
    {
        TransformType mode = ItemRenderContext.get();
        MatrixStack matrices = new MatrixStack();
        int light = ItemRenderContext.getLight();
        int overlay = OverlayTexture.DEFAULT_UV;
        Item item = this.get(stack);

        if (item != null)
        {
            GunProperties properties = item.properties;
            Form form = properties.getForm(mode);
            Transform transform = properties.getTransform(mode);
            boolean zoom = (mode == TransformType.FIRST_PERSON_LEFT_HAND || mode == TransformType.FIRST_PERSON_RIGHT_HAND) && BBSModClient.getGunZoom() != null && properties.getZoomForm() != null;

            if (zoom)
            {
                form = properties.getZoomForm();
                transform = properties.zoomTransform;
            }

            /* Preview zoom form */
            if (UIScreen.getCurrentMenu() instanceof UIModelBlockEditorMenu editorMenu && editorMenu.currentSection == editorMenu.sectionZoom)
            {
                form = editorMenu.getGunProperties().getZoomForm();
                transform = editorMenu.getGunProperties().zoomTransform;
            }

            if (form != null)
            {
                item.expiration = 20;

                Vector3f light0 = RenderSystem.shaderLightDirections[0];
                Vector3f light1 = RenderSystem.shaderLightDirections[1];

                matrices.push();
                matrices.translate(0.5F, 0F, 0.5F);
                MatrixStackUtils.applyTransform(matrices, transform);

                try (DepthState depth = new DepthState())
                {
                    if (mode == TransformType.GUI)
                    {
                        Matrix4f lighting = new Matrix4f().scaling(1F, -1F, 1F).rotateY(MathUtils.toRad(-22.5F)).rotateX(MathUtils.toRad(135F));

                        RenderSystem.setupLevelDiffuseLighting(new Vector3f(0.2F, 1F, -0.7F).normalize(), new Vector3f(-0.2F, 1F, 0.7F).normalize(), lighting);
                    }

                    RenderSystem.enableDepthTest();
                    FormUtilsClient.render(form, new FormRenderingContext()
                        .set(FormRenderType.fromModelMode(mode), item.formEntity, matrices, light, overlay, Minecraft.getMinecraft().getRenderPartialTicks())
                        .camera(WorldCamera.get()));
                }
                finally
                {
                    if (mode == TransformType.GUI)
                    {
                        RenderSystem.setShaderLights(light0, light1);
                    }

                    matrices.pop();
                }
            }
        }
    }

    public Item get(ItemStack stack)
    {
        if (stack == null || stack.getItem() != BBSMod.GUN_ITEM)
        {
            return null;
        }

        if (this.map.containsKey(stack))
        {
            return this.map.get(stack);
        }

        Item item = new Item(GunProperties.get(stack));

        this.map.put(stack, item);

        return item;
    }

    public static class Item
    {
        public GunProperties properties;
        public IEntity formEntity;
        public int expiration = 20;

        public Item(GunProperties properties)
        {
            this.properties = properties;
            this.formEntity = new StubEntity(Minecraft.getMinecraft().world);
        }
    }
}
