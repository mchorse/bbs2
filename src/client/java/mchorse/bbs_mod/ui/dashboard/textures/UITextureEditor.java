package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PNGEncoder;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Vector2i;

import java.io.File;
import java.util.function.Consumer;

public class UITextureEditor extends UIPixelsEditor
{
    private boolean dirty;

    private Consumer<Link> saveCallback;
    private Consumer<Link> renameCallback;
    private Runnable changedCallback = () -> {};
    private Runnable paletteChangedCallback = () -> {};
    private Consumer<Vector2i> analyzerSelectionCallback;
    private Texture analyzerOverlay;
    private float analyzerDarkness;

    public UITextureEditor()
    {
        super();
    }

    /**
     * Overwrites the document at its current path. Bound to Shift+click on the save icon
     * in {@link UITexturePainter}.
     */
    public void saveCurrentTexture()
    {
        Link link = this.getTexture();

        if (link == null)
        {
            return;
        }

        File file = this.writeTexture(link);

        if (file != null)
        {
            this.getContext().notifySuccess(UIKeys.TEXTURES_SAVE_NOTIFICATION.format(file.getName()));
        }
    }

    /**
     * Opens the save overlay (folder tree + filename). Bound to a plain click on the save
     * icon in {@link UITexturePainter}.
     */
    public void openSaveOverlay()
    {
        Link current = this.getTexture();

        if (current == null)
        {
            return;
        }

        UITextureSaveOverlayPanel panel = new UITextureSaveOverlayPanel(current, (link) ->
        {
            File file = this.writeTexture(link);

            if (file == null)
            {
                return false;
            }

            this.getContext().notifySuccess(UIKeys.TEXTURES_SAVE_NOTIFICATION.format(file.getName()));

            return true;
        });

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    /** Called from UITexturePainter resize icon. Opens the resize overlay. */
    public void openResizeOverlay()
    {
        if (this.document == null || this.document.layers.isEmpty())
        {
            return;
        }
        UIResizeTextureOverlayPanel overlayPanel = new UIResizeTextureOverlayPanel(this.w, this.h, (size, scale) ->
        {
            int newW = MathUtils.clamp(size.x, 1, 4096);
            int newH = MathUtils.clamp(size.y, 1, 4096);

            if (newW == this.w && newH == this.h)
            {
                return;
            }

            this.recordLayerChange(null, () ->
            {
                this.setSize(newW, newH, scale);
                this.setDirty(true);
            });
        });

        UIOverlay.addOverlay(this.getContext(), overlayPanel);
    }

    /** Called from UITexturePainter extract icon. Opens the extract frames overlay. */
    public void openExtractOverlay()
    {
        if (this.getTexture() == null || this.getPixels() == null)
        {
            return;
        }
        
        Pixels flattened = this.flattenLayers();
        if (flattened == null)
        {
            return;
        }
        
        UITextureExtractOverlayPanel panel = new UITextureExtractOverlayPanel(this.getTexture(), flattened);
        panel.onClose((e) -> flattened.delete());
        UIOverlay.addOverlay(this.getContext(), panel);
    }

    public UITextureEditor saveCallback(Consumer<Link> saveCallback)
    {
        this.saveCallback = saveCallback;

        return this;
    }

    /**
     * Invoked when a successful save changes the active document's path (Save As),
     * so the owning tab container can update its link and drop any duplicate tab.
     */
    public UITextureEditor renameCallback(Consumer<Link> renameCallback)
    {
        this.renameCallback = renameCallback;

        return this;
    }

    public Link getTexture()
    {
        return this.document == null ? null : this.document.link;
    }

    public boolean isDirty()
    {
        return this.dirty;
    }

    public void dirty()
    {
        this.setDirty(true);
    }

    public void setDirty(boolean dirty)
    {
        this.dirty = dirty;

        if (dirty)
        {
            this.changedCallback.run();
        }
    }

    public void changedCallback(Runnable callback)
    {
        this.changedCallback = callback;
    }

    public void paletteChangedCallback(Runnable callback)
    {
        this.paletteChangedCallback = callback;
    }

    public void analyzerSelectionCallback(Consumer<Vector2i> callback)
    {
        this.analyzerSelectionCallback = callback;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.analyzerSelectionCallback != null && context.mouseButton == 0 && Window.isCtrlPressed() && this.area.isInside(context))
        {
            this.finishStroke();
            this.analyzerSelectionCallback.accept(this.getHoverPixel(context.mouseX, context.mouseY));

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected void paletteWasChanged()
    {
        this.dirty = true;
        this.paletteChangedCallback.run();
    }

    public void setAnalyzerOverlay(Texture texture, float darkness)
    {
        this.analyzerOverlay = texture;
        this.analyzerDarkness = darkness;
    }

    @Override
    protected void renderCanvasOverlay(UIContext context)
    {
        if (this.analyzerOverlay != null && this.analyzerDarkness > 0)
        {
            int x = -this.w / 2;
            int y = -this.h / 2;
            Area area = this.calculate(x, y, x + this.w, y + this.h);

            context.batcher.fullTexturedBox(this.analyzerOverlay, Colors.setA(Colors.WHITE, this.analyzerDarkness), area.x, area.y, area.w, area.h);
        }
    }

    @Override
    public void wasChanged()
    {
        this.dirty();
    }

    /**
     * Validates {@code link}, flattens the layers and writes them to a PNG on disk, clearing the
     * dirty flag and firing the rename/save callbacks. Returns the written file on success, or
     * {@code null} after notifying the user about a wrong path or an I/O failure.
     */
    private File writeTexture(Link link)
    {
        if (!Link.isAssets(link) || !link.path.endsWith(".png"))
        {
            this.getContext().notifyError(UIKeys.TEXTURES_SAVE_WRONG_PATH);

            return null;
        }

        File file = BBSMod.getAssetsPath(link.path);

        if (link.path.contains("/"))
        {
            file.getParentFile().mkdirs();
        }

        Pixels pixels = this.flattenLayers();

        try
        {
            PNGEncoder.writeToFile(pixels, file);
            this.document.write(Document.datFile(file));

            this.setDirty(false);

            if (!link.equals(this.document.link))
            {
                this.document.link = link;

                if (this.renameCallback != null)
                {
                    this.renameCallback.accept(link);
                }
            }

            if (this.saveCallback != null)
            {
                this.saveCallback.accept(link);
            }

            return file;
        }
        catch (Exception e)
        {
            e.printStackTrace();

            this.getContext().notifyError(UIKeys.TEXTURES_EXPORT_OVERLAY_ERROR.format(file.getName()));

            return null;
        }
        finally
        {
            if (pixels != null)
            {
                pixels.delete();
            }
        }
    }

    /**
     * Adopt the document to edit. The editor takes ownership of the document and its layer
     * resources (freed on {@link #deleteTexture()}); the document already carries its link.
     */
    @Override
    public void setDocument(Document document)
    {
        super.setDocument(document);

        this.setDirty(false);
        this.setEditing(true);
        this.changedCallback.run();
    }

    @Override
    protected Texture getRenderTexture(UIContext context)
    {
        if (this.isEditing())
        {
            return super.getRenderTexture(context);
        }

        Texture original = context.render.getTextures().getTexture(this.getTexture());
        
        if (!this.isDirty())
        {
            return original;
        }
        
        return super.getRenderTexture(context);
    }
}
