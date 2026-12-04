package mchorse.bbs_mod.forms;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.events.register.RegisterFormRenderersEvent;
import mchorse.bbs_mod.forms.forms.AnchorForm;
import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.FramebufferForm;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.LabelForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ParticleForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.forms.TrailForm;
import mchorse.bbs_mod.forms.forms.VanillaParticleForm;
import mchorse.bbs_mod.forms.forms.VideoForm;
import mchorse.bbs_mod.forms.renderers.AnchorFormRenderer;
import mchorse.bbs_mod.forms.renderers.BillboardFormRenderer;
import mchorse.bbs_mod.forms.renderers.BlockFormRenderer;
import mchorse.bbs_mod.forms.renderers.ExtrudedFormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.FramebufferFormRenderer;
import mchorse.bbs_mod.forms.renderers.IFormRenderListener;
import mchorse.bbs_mod.forms.renderers.ItemFormRenderer;
import mchorse.bbs_mod.forms.renderers.LabelFormRenderer;
import mchorse.bbs_mod.forms.renderers.MobFormRenderer;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.ParticleFormRenderer;
import mchorse.bbs_mod.forms.renderers.StructureFormRenderer;
import mchorse.bbs_mod.forms.renderers.TrailFormRenderer;
import mchorse.bbs_mod.forms.renderers.VanillaParticleFormRenderer;
import mchorse.bbs_mod.forms.renderers.VideoFormRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.graphics.vertex.BufferBuilder;
import mchorse.bbs_mod.graphics.RenderLayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.Stack;

public class FormUtilsClient
{
    private static Map<Class, IFormRendererFactory> map = new HashMap<>();
    private static CustomVertexConsumerProvider customVertexConsumerProvider;
    private static Stack<Form> currentForm = new Stack<>();
    private static Stack<FormRenderingContext> currentContext = new Stack<>();
    private static Set<String> reportedErrors = new HashSet<>();
    private static List<IFormRenderListener> renderListeners = new ArrayList<>();

    static
    {
        customVertexConsumerProvider = new CustomVertexConsumerProvider(new BufferBuilder(1536), new HashMap<>());

        register(BillboardForm.class, BillboardFormRenderer::new);
        register(ExtrudedForm.class, ExtrudedFormRenderer::new);
        register(LabelForm.class, LabelFormRenderer::new);
        register(ModelForm.class, ModelFormRenderer::new);
        register(ParticleForm.class, ParticleFormRenderer::new);
        register(BlockForm.class, BlockFormRenderer::new);
        register(ItemForm.class, ItemFormRenderer::new);
        register(AnchorForm.class, AnchorFormRenderer::new);
        register(MobForm.class, MobFormRenderer::new);
        register(VanillaParticleForm.class, VanillaParticleFormRenderer::new);
        register(TrailForm.class, TrailFormRenderer::new);
        register(StructureForm.class, StructureFormRenderer::new);
        register(FramebufferForm.class, FramebufferFormRenderer::new);
        register(VideoForm.class, VideoFormRenderer::new);

        BBSMod.events.post(new RegisterFormRenderersEvent());
    }

    public static IBoneHierarchy getBoneHierarchy(Form form)
    {
        if (form instanceof MobForm mob)
        {
            return MobFormRenderer.getRig(mob);
        }

        if (form instanceof ModelForm model)
        {
            ModelInstance instance = ModelFormRenderer.getModel(model);

            return instance == null ? null : instance.model;
        }

        return null;
    }

    public static CustomVertexConsumerProvider getProvider()
    {
        return customVertexConsumerProvider;
    }

    public static <T extends Form> void register(Class<T> clazz, IFormRendererFactory<T> function)
    {
        map.put(clazz, function);
    }

    public static void addRenderListener(IFormRenderListener listener)
    {
        renderListeners.add(listener);
    }

    public static boolean isPicking()
    {
        return !currentContext.isEmpty() && currentContext.peek() != null && currentContext.peek().isPicking();
    }

    public static Form getCurrentForm()
    {
        return currentForm.isEmpty() ? null : currentForm.peek();
    }

    public static FormRenderer getRenderer(Form form)
    {
        if (form == null)
        {
            return null;
        }

        if (form.getRenderer() instanceof FormRenderer renderer)
        {
            return renderer;
        }

        IFormRendererFactory factory = map.get(form.getClass());

        if (factory != null)
        {
            FormRenderer formRenderer = factory.create(form);

            form.setRenderer(formRenderer);

            return formRenderer;
        }

        return null;
    }

    public static void renderUI(Form form, UIContext context, int x1, int y1, int x2, int y2)
    {
        if (BBSSettings.cacheFormThumbnails != null && BBSSettings.cacheFormThumbnails.get())
        {
            FormThumbnails.render(form, context, x1, y1, x2, y2);

            return;
        }

        FormThumbnails.clear();
        renderUILive(form, context, x1, y1, x2, y2);
    }

    static void renderUILive(Form form, UIContext context, int x1, int y1, int x2, int y2)
    {
        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            currentContext.push(null);

            try
            {
                renderer.renderUI(context, x1, y1, x2, y2);
            }
            finally
            {
                currentContext.pop();
            }
        }
    }

    public static void render(Form form, FormRenderingContext context)
    {
        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            currentForm.push(form);
            currentContext.push(context);

            for (IFormRenderListener listener : renderListeners)
            {
                listener.beforeRender(form, context);
            }

            try
            {
                renderer.render(context);
            }
            catch (Exception e)
            {
                /* Renders run every frame, so report each distinct failure only once. */
                if (reportedErrors.add(renderer.getClass().getName() + ": " + e))
                {
                    System.err.println("Failed to render form " + form.getFormId() + ":");
                    e.printStackTrace();
                }
            }

            for (int i = renderListeners.size() - 1; i >= 0; i--)
            {
                renderListeners.get(i).afterRender(form, context);
            }

            currentContext.pop();
            currentForm.pop();
        }
    }

    public static List<String> getBones(Form form)
    {
        FormRenderer renderer = getRenderer(form);

        if (renderer != null)
        {
            return renderer.getBones();
        }

        return Collections.emptyList();
    }

    public static interface IFormRendererFactory <T extends Form>
    {
        public FormRenderer<T> create(T form);
    }
}
