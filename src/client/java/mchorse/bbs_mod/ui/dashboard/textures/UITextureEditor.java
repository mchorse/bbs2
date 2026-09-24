package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.undo.PixelsUndo;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PNGEncoder;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Vector2i;

import java.io.File;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Deque;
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
    protected void wasChanged()
    {
        this.dirty();
    }

    @Override
    protected void onFillAt(Vector2i pixel)
    {
        if (!this.isEditing() || this.getPixels() == null)
        {
            return;
        }

        this.fillColor(pixel, this.getActiveDrawColor(), Window.isShiftPressed());
    }

    public void fillColor(Vector2i pixel, Color color, boolean colorReplace)
    {
        this.fillColor(pixel, color, colorReplace, null);
    }

    public void fillColor(Vector2i pixel, Color color, boolean colorReplace, BitSet mask)
    {
        if (!this.isEditing() || this.getPixels() == null || this.undoManager == null)
        {
            return;
        }

        /* pixel is in document space; the active layer's buffer is shifted by its move-tool offset,
         * so subtract the offset to index the layer and add it back for document-space checks. */
        int ox = this.getActiveOffsetX();
        int oy = this.getActiveOffsetY();

        PixelsUndo pixelsUndo = new PixelsUndo();
        pixelsUndo.layerIndex = this.document == null ? -1 : this.document.activeLayerIndex;
        Pixels pixels = this.getPixels();

        if (pixel.x < ox || pixel.y < oy || pixel.x - ox >= pixels.width || pixel.y - oy >= pixels.height)
        {
            return;
        }

        Color target = pixels.getColor(pixel.x - ox, pixel.y - oy);

        if (target == null)
        {
            return;
        }

        target = target.copy();

        if (colorReplace)
        {
            for (int x = 0; x < pixels.width; x++)
            {
                for (int y = 0; y < pixels.height; y++)
                {
                    if (!this.isInsideFillRegion(x + ox, y + oy, mask))
                    {
                        continue;
                    }

                    Color current = pixels.getColor(x, y);

                    if (current.getARGBColor() == target.getARGBColor())
                    {
                        this.fillPixel(pixelsUndo, pixels, x, y, color);
                    }
                }
            }
        }
        else
        {
            this.floodFill(pixelsUndo, pixels, pixel.x - ox, pixel.y - oy, target.getARGBColor(), color.getARGBColor(), ox, oy, mask);
        }

        this.finishFill(pixelsUndo);
    }

    public void fillRegion(BitSet mask)
    {
        if (!this.isEditing() || this.getPixels() == null || this.undoManager == null)
        {
            return;
        }

        PixelsUndo undo = new PixelsUndo();
        undo.layerIndex = this.document == null ? -1 : this.document.activeLayerIndex;
        Pixels pixels = this.getPixels();
        Color color = this.getActiveDrawColor();
        int ox = this.getActiveOffsetX();
        int oy = this.getActiveOffsetY();

        for (int index = mask.nextSetBit(0); index >= 0 && index < this.w * this.h; index = mask.nextSetBit(index + 1))
        {
            int x = index % this.w;
            int y = index / this.w;

            if (this.isInsideSelection(x, y))
            {
                this.fillPixel(undo, pixels, x - ox, y - oy, color);
            }
        }

        this.finishFill(undo);
    }

    private boolean isInsideFillRegion(int x, int y, BitSet mask)
    {
        return this.isInsideSelection(x, y)
            && (mask == null || x >= 0 && y >= 0 && x < this.w && y < this.h && mask.get(y * this.w + x));
    }

    private void fillPixel(PixelsUndo undo, Pixels pixels, int x, int y, Color color)
    {
        if (x < 0 || y < 0 || x >= pixels.width || y >= pixels.height)
        {
            return;
        }

        Color current = pixels.getColor(x, y);

        if (current == null || this.isAlphaLockEnabled() && current.a <= 0F)
        {
            return;
        }

        if (this.isAlphaLockEnabled())
        {
            color = color.copy();
            color.a = current.a;
        }

        if (current.getARGBColor() != color.getARGBColor())
        {
            undo.setColor(pixels, x, y, color);
        }
    }

    private void finishFill(PixelsUndo undo)
    {
        if (!undo.pixels.isEmpty())
        {
            this.undoManager.pushUndo(undo);
            this.updateTexture();
            this.wasChanged();
        }
    }

    private void floodFill(PixelsUndo undo, Pixels pixels, int x, int y, int targetColor, int replacementColor, int ox, int oy, BitSet mask)
    {
        Color color = new Color().set(replacementColor, true);

        if (this.isAlphaLockEnabled())
        {
            color.a = (targetColor >>> 24) / 255F;
        }

        if (targetColor == color.getARGBColor())
        {
            return;
        }

        Deque<Vector2i> queue = new ArrayDeque<>();
        queue.add(new Vector2i(x, y));

        while (!queue.isEmpty())
        {
            Vector2i point = queue.removeFirst();
            int px = point.x;
            int py = point.y;

            if (px < 0 || py < 0 || px >= pixels.width || py >= pixels.height)
            {
                continue;
            }

            if (!this.isInsideFillRegion(px + ox, py + oy, mask))
            {
                continue;
            }

            Color current = pixels.getColor(px, py);
            if (current == null || current.getARGBColor() != targetColor)
            {
                continue;
            }

            if (this.isAlphaLockEnabled() && current.a <= 0F)
            {
                continue;
            }

            undo.setColor(pixels, px, py, color);

            queue.add(new Vector2i(px + 1, py));
            queue.add(new Vector2i(px - 1, py));
            queue.add(new Vector2i(px, py + 1));
            queue.add(new Vector2i(px, py - 1));
        }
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
