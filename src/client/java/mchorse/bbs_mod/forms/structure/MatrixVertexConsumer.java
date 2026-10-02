package mchorse.bbs_mod.forms.structure;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mchorse.bbs_mod.graphics.DelegatingVertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class MatrixVertexConsumer extends DelegatingVertexConsumer
{
    private final PoseStack.Pose entry;

    public MatrixVertexConsumer(VertexConsumer delegate, PoseStack.Pose entry)
    {
        super(delegate);

        this.entry = entry;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z)
    {
        this.consumer.addVertex(this.entry, x, y, z);

        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z)
    {
        this.consumer.setNormal(this.entry, x, y, z);

        return this;
    }
}
