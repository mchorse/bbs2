package mchorse.bbs_mod.graphics;

import mchorse.bbs_mod.utils.NativeBufferStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

public class DrawContext
{
    private final Minecraft client;
    private final MatrixStack matrices = new MatrixStack();
    private final Deque<int[]> scissors = new ArrayDeque<>();

    public DrawContext(Minecraft client)
    {
        this.client = client;
    }

    public MatrixStack getMatrices()
    {
        return this.matrices;
    }

    public void enableScissor(int left, int top, int right, int bottom)
    {
        if (!this.scissors.isEmpty())
        {
            int[] current = this.scissors.peek();

            left = Math.max(left, current[0]);
            top = Math.max(top, current[1]);
            right = Math.min(right, current[2]);
            bottom = Math.min(bottom, current[3]);
        }

        this.scissors.push(new int[] {left, top, right, bottom});
        this.applyScissor();
    }

    public void disableScissor()
    {
        if (!this.scissors.isEmpty())
        {
            this.scissors.pop();
        }

        this.applyScissor();
    }

    private void applyScissor()
    {
        if (this.scissors.isEmpty())
        {
            RenderSystem.disableScissor();

            return;
        }

        int scale = new ScaledResolution(this.client).getScaleFactor();
        int[] box = this.scissors.peek();

        RenderSystem.enableScissor(box[0] * scale, this.client.displayHeight - box[3] * scale, Math.max(0, box[2] - box[0]) * scale, Math.max(0, box[3] - box[1]) * scale);
    }

    public void drawText(FontRenderer renderer, String text, int x, int y, int color, boolean shadow)
    {
        this.render(() ->
        {
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0F);
            renderer.drawString(text, x, y, color, shadow);
        });
    }

    public void drawItem(ItemStack stack, int x, int y)
    {
        this.render(() ->
        {
            RenderHelper.enableGUIStandardItemLighting();
            this.client.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
            RenderHelper.disableStandardItemLighting();
        });
    }

    public void drawItemInSlot(FontRenderer renderer, ItemStack stack, int x, int y)
    {
        this.render(() -> this.client.getRenderItem().renderItemOverlayIntoGUI(renderer, stack, x, y, null));
    }

    private void render(Runnable runnable)
    {
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        float[] color = RenderSystem.getLegacyColor();

        GL20.glUseProgram(0);
        GlStateManager.pushMatrix();

        try (LegacyRenderState state = new LegacyRenderState(); NativeBufferStack buffers = NativeBufferStack.stackPush())
        {
            FloatBuffer matrix = buffers.mallocFloat(16);

            this.matrices.peek().getPositionMatrix().get(matrix);
            GL11.glMultMatrix(matrix);
            runnable.run();
        }
        finally
        {
            GlStateManager.popMatrix();
            GlStateManager.resetColor();
            GlStateManager.color(color[0], color[1], color[2], color[3]);
            GL20.glUseProgram(program);
        }
    }

    public void draw()
    {
        GL11.glFlush();
    }
}
