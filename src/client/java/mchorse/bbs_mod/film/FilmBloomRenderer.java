package mchorse.bbs_mod.film;

import mchorse.bbs_mod.graphics.RenderSystem;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.graphics.Framebuffer;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.shaders.ShaderProgram;

import java.util.ArrayList;
import java.util.List;

public class FilmBloomRenderer
{
    private static final int MAX_LEVELS = 8;
    private static final int MIN_SIZE = 4;

    private static final int PREFILTER = 0;
    private static final int DOWNSAMPLE = 1;
    private static final int UPSAMPLE = 2;
    private static final int COMPOSITE = 3;

    private final List<Framebuffer> down = new ArrayList<>();
    private final List<Framebuffer> up = new ArrayList<>();
    private int width;
    private int height;

    public void render(Framebuffer source, Framebuffer destination, Filter.Pass pass, ShaderProgram shader)
    {
        Texture texture = source.getMainTexture();

        this.resize(texture.width, texture.height);

        float[] parameters = pass.parameters();

        RenderSystem.setShader(() -> shader);
        shader.getUniform("Parameters").set(parameters[0], parameters[1], parameters[2]);
        shader.getUniform("Strength").set(pass.strength());

        int last = this.down.size() - 1;

        for (int i = 0; i <= last; i++)
        {
            Framebuffer input = i == 0 ? source : this.down.get(i - 1);

            this.draw(shader, i == 0 ? PREFILTER : DOWNSAMPLE, this.down.get(i), input, null);
        }

        for (int i = last - 1; i >= 0; i--)
        {
            Framebuffer smaller = i == last - 1 ? this.down.get(last) : this.up.get(i + 1);

            this.draw(shader, UPSAMPLE, this.up.get(i), smaller, this.down.get(i));
        }

        Framebuffer bloom = last == 0 ? this.down.get(0) : this.up.get(0);

        this.draw(shader, COMPOSITE, destination, source, bloom);
    }

    private void draw(ShaderProgram shader, int mode, Framebuffer target, Framebuffer first, Framebuffer second)
    {
        target.apply();
        RenderSystem.setShaderTexture(0, first.getMainTexture().id);
        RenderSystem.setShaderTexture(1, second == null ? 0 : second.getMainTexture().id);
        shader.getUniform("Mode").set(mode);
        FilmPostProcessingRenderer.draw();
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
            this.down.add(FilmPostProcessingRenderer.createFramebuffer(w, h));
            this.up.add(FilmPostProcessingRenderer.createFramebuffer(w, h));

            w = Math.max(w / 2, 1);
            h = Math.max(h / 2, 1);
        }
        while (this.down.size() < MAX_LEVELS && Math.min(w, h) >= MIN_SIZE);

        this.up.remove(this.up.size() - 1).delete();
    }

    public void close()
    {
        for (Framebuffer framebuffer : this.down)
        {
            framebuffer.delete();
        }

        for (Framebuffer framebuffer : this.up)
        {
            framebuffer.delete();
        }

        this.down.clear();
        this.up.clear();
        this.width = 0;
        this.height = 0;
    }
}
