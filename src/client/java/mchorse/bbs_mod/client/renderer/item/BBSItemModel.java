package mchorse.bbs_mod.client.renderer.item;

import com.mojang.serialization.MapCodec;
import mchorse.bbs_mod.BBSModClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

public final class BBSItemModel implements ItemModel
{
    private final Matrix4f transform;

    public BBSItemModel(Matrix4fc transform)
    {
        this.transform = new Matrix4f(transform).translate(-0.5F, -0.5F, -0.5F);
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext mode, ClientLevel level, ItemOwner owner, int seed)
    {
        FormItemRenderer renderer = BBSModClient.getFormItemRenderer(stack);
        FormItemRenderer.State state = renderer == null ? null : renderer.extract(stack, mode);

        if (state == null)
        {
            return;
        }

        state = renderer.preparePreview(state);

        List<Vector3fc> extents = new ArrayList<>();

        renderer.getExtents(extents::add);

        Vector3fc[] bounds = state.extents().length == 0 ? extents.toArray(Vector3fc[]::new) : state.extents();
        ItemStackRenderState.LayerRenderState layer = output.newLayer();

        layer.setExtents(() -> bounds);
        layer.setLocalTransform(this.transform);
        layer.setupSpecialModel(renderer, state);
        layer.setUsesBlockLight(false);
        output.appendModelIdentityElement(this);
        output.appendModelIdentityElement(state.entity());
        output.appendModelIdentityElement(mode);
        output.setAnimated();
        output.setOversizedInGui(true);
    }

    public record Unbaked() implements ItemModel.Unbaked
    {
        public static final MapCodec<Unbaked> CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public MapCodec<Unbaked> type()
        {
            return CODEC;
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transform)
        {
            return new BBSItemModel(transform);
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver)
        {}
    }
}
