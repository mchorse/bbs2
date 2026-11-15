package mchorse.bbs_mod.film;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.graphics.shader.BBSShader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FilmBloomRenderer implements AutoCloseable
{
    private static final int MAX_LEVELS = 8;
    private static final int MIN_SIZE = 4;

    private static final int PREFILTER = 0;
    private static final int DOWNSAMPLE = 1;
    private static final int UPSAMPLE = 2;
    private static final int COMPOSITE = 3;

    private final List<RenderTarget> down = new ArrayList<>();
    private final List<RenderTarget> up = new ArrayList<>();
    private int width;
    private int height;

    public void render(CommandEncoder encoder, GpuTextureView source, GpuTextureView destination, int width, int height, Filter.Pass pass, BBSShader shader)
    {
        this.resize(width, height);

        float[] parameters = pass.parameters();

        shader.getUniform("Parameters").set(parameters[0], parameters[1], parameters[2]);
        shader.getUniform("Strength").set(pass.strength());

        int last = this.down.size() - 1;

        for (int i = 0; i <= last; i++)
        {
            GpuTextureView input = i == 0 ? source : this.down.get(i - 1).getColorTextureView();

            /* The down passes read only Sampler0, but every sampler of the layout needs a texture */
            this.draw(encoder, shader, i == 0 ? PREFILTER : DOWNSAMPLE, this.down.get(i).getColorTextureView(), input, input);
        }

        for (int i = last - 1; i >= 0; i--)
        {
            RenderTarget smaller = i == last - 1 ? this.down.get(last) : this.up.get(i + 1);

            this.draw(encoder, shader, UPSAMPLE, this.up.get(i).getColorTextureView(), smaller.getColorTextureView(), this.down.get(i).getColorTextureView());
        }

        RenderTarget bloom = last == 0 ? this.down.get(0) : this.up.get(0);

        this.draw(encoder, shader, COMPOSITE, destination, source, bloom.getColorTextureView());
    }

    private void draw(CommandEncoder encoder, BBSShader shader, int mode, GpuTextureView target, GpuTextureView first, GpuTextureView second)
    {
        shader.getUniform("Mode").set(mode);
        FilmPostProcessingRenderer.draw(encoder, shader, Map.of("Sampler0", first, "Sampler1", second), target, ColorTargetState.WRITE_ALL, Optional.empty());
    }

    private void resize(int width, int height)
    {
        if (this.width == width && this.height == height && !this.down.isEmpty())
        {
            return;
        }

        this.close();

        this.width = width;
        this.height = height;

        int w = Math.max(width / 2, 1);
        int h = Math.max(height / 2, 1);

        do
        {
            this.down.add(FilmPostProcessingRenderer.createTarget("BBS film bloom down", w, h));
            this.up.add(FilmPostProcessingRenderer.createTarget("BBS film bloom up", w, h));

            w = Math.max(w / 2, 1);
            h = Math.max(h / 2, 1);
        }
        while (this.down.size() < MAX_LEVELS && Math.min(w, h) >= MIN_SIZE);

        this.up.remove(this.up.size() - 1).destroyBuffers();
    }

    @Override
    public void close()
    {
        for (RenderTarget target : this.down)
        {
            target.destroyBuffers();
        }

        for (RenderTarget target : this.up)
        {
            target.destroyBuffers();
        }

        this.down.clear();
        this.up.clear();
        this.width = 0;
        this.height = 0;
    }
}
