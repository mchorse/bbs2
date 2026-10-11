package mchorse.bbs_mod.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Timer;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.List;

/**
 * Access to private vanilla members, by SRG name (Forge remaps them to MCP
 * names in the development environment).
 */
public final class VanillaAccess
{
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    private static final MethodHandle LIGHTMAP_COLORS = getter(EntityRenderer.class, "field_78504_Q");
    private static final MethodHandle GET_FRAME_COUNT = getter(EntityRenderer.class, "field_175084_ae");
    private static final MethodHandle SET_FRAME_COUNT = setter(EntityRenderer.class, "field_175084_ae");
    private static final MethodHandle RENDER_INFOS = getter(RenderGlobal.class, "field_72755_R");
    private static final MethodHandle RENDER_DISPATCHER = getter(RenderGlobal.class, "field_174995_M");
    private static final MethodHandle OUTLINE_FRAMEBUFFER = getter(RenderGlobal.class, "field_175015_z");
    private static final MethodHandle RENDER_INFO_CHUNK = getter(renderInfoClass(), "field_178036_a");
    private static final MethodHandle SET_FRAMEBUFFER = setter(Minecraft.class, "field_147124_at");
    private static final MethodHandle SET_SHADOW_SIZE = setter(Render.class, "field_76989_e");
    private static final MethodHandle SET_LAST_SYNC_CLOCK = setter(Timer.class, "field_74277_g");
    private static final MethodHandle RENDER_SHADOW = method(Render.class, "func_76975_c", void.class, Entity.class, double.class, double.class, double.class, float.class, float.class);
    private static final MethodHandle HANDLE_ROTATION_FLOAT = method(RenderLivingBase.class, "func_77044_a", float.class, EntityLivingBase.class, float.class);
    private static final MethodHandle GET_SWING_PROGRESS = method(RenderLivingBase.class, "func_77040_d", float.class, EntityLivingBase.class, float.class);
    private static final MethodHandle APPLY_ROTATIONS = method(RenderLivingBase.class, "func_77043_a", void.class, EntityLivingBase.class, float.class, float.class, float.class);
    private static final MethodHandle PRE_RENDER_CALLBACK = method(RenderLivingBase.class, "func_77041_b", void.class, EntityLivingBase.class, float.class);
    private static final MethodHandle SET_MODEL_VISIBILITIES = method(RenderPlayer.class, "func_177137_d", void.class, AbstractClientPlayer.class);
    private static final MethodHandle RENDER_ITEM_MODEL = method(RenderItem.class, "func_184394_a", void.class, ItemStack.class, IBakedModel.class, TransformType.class, boolean.class);

    private static Class<?> renderInfoClass()
    {
        try
        {
            return Class.forName("net.minecraft.client.renderer.RenderGlobal$ContainerLocalRenderInformation");
        }
        catch (ClassNotFoundException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static MethodHandle getter(Class<?> owner, String srgName)
    {
        try
        {
            return LOOKUP.unreflectGetter(ObfuscationReflectionHelper.findField(owner, srgName));
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static MethodHandle setter(Class<?> owner, String srgName)
    {
        try
        {
            return LOOKUP.unreflectSetter(ObfuscationReflectionHelper.findField(owner, srgName));
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static MethodHandle method(Class<?> owner, String srgName, Class<?> returnType, Class<?>... parameters)
    {
        try
        {
            return LOOKUP.unreflect(ObfuscationReflectionHelper.findMethod(owner, srgName, returnType, parameters));
        }
        catch (IllegalAccessException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static RuntimeException rethrow(Throwable throwable)
    {
        if (throwable instanceof RuntimeException)
        {
            return (RuntimeException) throwable;
        }

        if (throwable instanceof Error)
        {
            throw (Error) throwable;
        }

        return new IllegalStateException(throwable);
    }

    public static int[] getLightmapColors(EntityRenderer renderer)
    {
        try
        {
            return (int[]) LIGHTMAP_COLORS.invokeExact(renderer);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static int getFrameCount(EntityRenderer renderer)
    {
        try
        {
            return (int) GET_FRAME_COUNT.invokeExact(renderer);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void setFrameCount(EntityRenderer renderer, int frameCount)
    {
        try
        {
            SET_FRAME_COUNT.invokeExact(renderer, frameCount);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static List<?> getRenderInfos(RenderGlobal renderGlobal)
    {
        try
        {
            return (List<?>) RENDER_INFOS.invoke(renderGlobal);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static ChunkRenderDispatcher getRenderDispatcher(RenderGlobal renderGlobal)
    {
        try
        {
            return (ChunkRenderDispatcher) RENDER_DISPATCHER.invokeExact(renderGlobal);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static Framebuffer getOutlineFramebuffer(RenderGlobal renderGlobal)
    {
        try
        {
            return (Framebuffer) OUTLINE_FRAMEBUFFER.invokeExact(renderGlobal);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    /**
     * @param info an element of {@link #getRenderInfos(RenderGlobal)}
     */
    public static RenderChunk getRenderInfoChunk(Object info)
    {
        try
        {
            return (RenderChunk) RENDER_INFO_CHUNK.invoke(info);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void setFramebuffer(Minecraft minecraft, Framebuffer framebuffer)
    {
        try
        {
            SET_FRAMEBUFFER.invokeExact(minecraft, framebuffer);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void setShadowSize(Render<?> renderer, float size)
    {
        try
        {
            SET_SHADOW_SIZE.invoke(renderer, size);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void setLastSyncSysClock(Timer timer, long time)
    {
        try
        {
            SET_LAST_SYNC_CLOCK.invokeExact(timer, time);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void renderShadow(Render<?> renderer, Entity entity, double x, double y, double z, float opacity, float transition)
    {
        try
        {
            RENDER_SHADOW.invoke(renderer, entity, x, y, z, opacity, transition);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static float handleRotationFloat(RenderLivingBase<?> renderer, EntityLivingBase entity, float transition)
    {
        try
        {
            return (float) HANDLE_ROTATION_FLOAT.invoke(renderer, entity, transition);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static float getSwingProgress(RenderLivingBase<?> renderer, EntityLivingBase entity, float transition)
    {
        try
        {
            return (float) GET_SWING_PROGRESS.invoke(renderer, entity, transition);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void applyRotations(RenderLivingBase<?> renderer, EntityLivingBase entity, float animationProgress, float bodyYaw, float transition)
    {
        try
        {
            APPLY_ROTATIONS.invoke(renderer, entity, animationProgress, bodyYaw, transition);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void preRenderCallback(RenderLivingBase<?> renderer, EntityLivingBase entity, float transition)
    {
        try
        {
            PRE_RENDER_CALLBACK.invoke(renderer, entity, transition);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void setModelVisibilities(RenderPlayer renderer, AbstractClientPlayer player)
    {
        try
        {
            SET_MODEL_VISIBILITIES.invokeExact(renderer, player);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    public static void renderItemModel(RenderItem renderer, ItemStack stack, IBakedModel model, TransformType type, boolean leftHanded)
    {
        try
        {
            RENDER_ITEM_MODEL.invokeExact(renderer, stack, model, type, leftHanded);
        }
        catch (Throwable e)
        {
            throw rethrow(e);
        }
    }

    private VanillaAccess()
    {}
}
