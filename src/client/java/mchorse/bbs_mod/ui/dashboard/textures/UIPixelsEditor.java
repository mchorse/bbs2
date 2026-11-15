package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFilter;
import mchorse.bbs_mod.graphics.window.ImageClipboard;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.data.TextureLayer;
import mchorse.bbs_mod.ui.dashboard.textures.tools.ITextureTool;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureBrush;
import mchorse.bbs_mod.ui.dashboard.textures.tools.TextureTools;
import mchorse.bbs_mod.ui.dashboard.textures.undo.LayerStateUndo;
import mchorse.bbs_mod.ui.dashboard.textures.undo.PaletteUndo;
import mchorse.bbs_mod.ui.dashboard.textures.undo.PixelsUndo;
import mchorse.bbs_mod.ui.dashboard.textures.undo.SelectionUndo;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.UICanvasEditor;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import mchorse.bbs_mod.utils.undo.CompoundUndo;
import mchorse.bbs_mod.utils.undo.IUndo;
import mchorse.bbs_mod.utils.undo.UndoManager;
import org.joml.Vector2i;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class UIPixelsEditor extends UICanvasEditor
{
    private static final int UNDO_HISTORY_LIMIT = 50;

    public UIElement toolbar;

    protected Document document;

    private Texture temporary;
    private Pixels pixels;

    private boolean editing;
    private final Color drawColor = new Color();
    private boolean strokeEraser;
    private float strokeEraserOpacity;
    private boolean strokeBuildUp;
    private final Color blendedStrokeColor = new Color();
    private final Color weightedStrokeColor = new Color();
    private final Map<Integer, Float> strokeStrengths = new HashMap<>();
    private boolean strokeChanged;
    private Supplier<Vector2i> externalHover;
    private Runnable beforeDocumentChange = () -> {};
    private Texture temporaryFlat;
    private long brushPreviewRevision;

    private final TextureSelection selection = new TextureSelection();

    protected UndoManager<Document> undoManager;
    private PixelsUndo pixelsUndo;

    /** Notified after an undo/redo rebuilds or reorders layers, so the owning UI can refresh. */
    private Runnable layersChangedCallback = () -> {};

    private Supplier<Float> backgroundSupplier = () -> 0.7F;
    private Supplier<Boolean> alphaLockSupplier = () -> false;

    private TextureTools tools;

    /** Tool of the current left button gesture, so a tool switch mid-drag (Alt eyedropper) doesn't cut it. */
    private ITextureTool gestureTool;

    /** True while the current gesture runs the active tool's right mouse button tool. */
    private boolean secondaryTool;

    public UIPixelsEditor()
    {
        super();

        this.toolbar = new UIElement();
        this.toolbar.relative(this).w(1F).h(30).row(0).resize().padding(5);

        this.add(this.toolbar);

        IKey category = UIKeys.TEXTURES_KEYS_CATEGORY;
        Supplier<Boolean> texture = () -> this.pixels != null;
        Supplier<Boolean> editing = () -> this.editing;

        this.keys().register(Keys.COPY, this::copyImage).label(UIKeys.TEXTURES_COPY_IMAGE).inside().active(texture).category(category);
        this.keys().register(Keys.PIXEL_COPY_HEX, this::copyPixel).label(UIKeys.TEXTURES_VIEWER_CONTEXT_COPY_HEX).inside().active(texture).category(category);
        this.keys().register(Keys.CUT, this::cut).label(UIKeys.GENERAL_CUT).inside().active(editing).category(category);
        this.keys().register(Keys.PASTE, this::pasteImage).label(UIKeys.TEXTURES_PASTE_IMAGE).inside().active(editing).category(category);
        this.keys().register(Keys.UNDO, this::undo).inside().active(editing).category(category);
        this.keys().register(Keys.REDO, this::redo).inside().active(editing).category(category);
        this.keys().register(Keys.PIXEL_DESELECT, this::clearSelection).inside().active(editing).category(category);
        this.keys().register(Keys.PIXEL_INVERT_SELECTION, () ->
        {
            this.invertSelection();
            UIUtils.playClick();
        }).inside().active(editing).category(category);
        this.keys().register(Keys.PIXEL_VIEW_ALL, this::resetView).inside().label(UIKeys.TEXTURES_KEYS_VIEW_ALL).category(category);

        this.setEditing(false);
    }

    public void clearSelection()
    {
        this.recordSelectionChange(this.selection::clear);
    }

    public void invertSelection()
    {
        if (this.editing)
        {
            this.recordSelectionChange(this.selection::invert);
        }
    }

    public void recordSelectionChange(Runnable mutation)
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        TextureSelection.State before = this.selection.save();

        mutation.run();
        this.pushSelectionUndo(before);
    }

    public void pushSelectionUndo(TextureSelection.State before)
    {
        TextureSelection.State after = this.selection.save();

        if (this.undoManager != null && !before.equals(after))
        {
            this.undoManager.pushUndo(new SelectionUndo(this.selection, before, after));
        }
    }

    public TextureSelection getSelection()
    {
        return this.selection;
    }

    /** Whether there is a non-empty pixel selection (a real region, not the implicit whole-canvas). */
    public boolean hasSelection()
    {
        return !this.selection.isEmpty();
    }

    /**
     * Cuts the current selection out of the active layer and moves it onto a new layer above it.
     * The new layer is document-sized with a zero offset, so the lifted pixels keep their on-canvas
     * position. Recorded as a single undo step (the cut and the new layer are captured together).
     */
    public void createLayerFromSelection()
    {
        TextureLayer source = this.document == null ? null : this.document.getActiveLayer();

        if (source == null || !this.hasSelection())
        {
            return;
        }

        this.recordLayerChange(null, () ->
        {
            int ox = source.offsetX;
            int oy = source.offsetY;
            int w = this.document.width;
            int h = this.document.height;
            Pixels lifted = Pixels.fromSize(w, h);
            Color transparent = new Color(0F, 0F, 0F, 0F);

            for (int dx = 0; dx < w; dx++)
            {
                for (int dy = 0; dy < h; dy++)
                {
                    if (!this.isInsideSelection(dx, dy))
                    {
                        continue;
                    }

                    int lx = dx - ox;
                    int ly = dy - oy;

                    if (lx < 0 || ly < 0 || lx >= source.pixels.width || ly >= source.pixels.height)
                    {
                        continue;
                    }

                    Color color = source.pixels.getColor(lx, ly);

                    if (color != null)
                    {
                        lifted.setColor(dx, dy, color);
                        source.pixels.setColor(lx, ly, transparent);
                    }
                }
            }

            source.updateTexture();

            int index = this.document.activeLayerIndex + 1;

            this.document.layers.add(index, new TextureLayer(UIKeys.TEXTURES_LAYERS_DEFAULT_NAME.format(String.valueOf(this.document.layers.size() + 1)).get(), lifted));
            this.setActiveLayer(index);
            this.selection.clear();
        });
    }

    public boolean isInsideSelection(int x, int y)
    {
        return this.selection.isInside(x, y);
    }

    public UIPixelsEditor backgroundSupplier(Supplier<Float> supplier)
    {
        this.backgroundSupplier = supplier;

        return this;
    }

    public UIPixelsEditor alphaLockSupplier(Supplier<Boolean> supplier)
    {
        this.alphaLockSupplier = supplier != null ? supplier : () -> false;

        return this;
    }

    public UIPixelsEditor tools(TextureTools tools)
    {
        this.tools = tools;

        return this;
    }

    public ITextureTool getActiveTool()
    {
        return this.tools == null ? null : this.tools.getActive();
    }

    public void selectLayerBounds()
    {
        if (this.pixels == null)
        {
            return;
        }

        /* The selection mask lives in document space, but the layer's pixels are shifted by its
         * move-tool offset, so map each opaque pixel to document coordinates (and skip anything the
         * offset pushed off-canvas). */
        int ox = this.getActiveOffsetX();
        int oy = this.getActiveOffsetY();

        boolean[][] mask = this.selection.createMask();

        for (int x = 0; x < this.pixels.width; x++)
        {
            for (int y = 0; y < this.pixels.height; y++)
            {
                Color color = this.pixels.getColor(x, y);

                if (color != null && color.a > 0F)
                {
                    int dx = x + ox;
                    int dy = y + oy;

                    if (dx >= 0 && dy >= 0 && dx < this.w && dy < this.h)
                    {
                        mask[dx][dy] = true;
                    }
                }
            }
        }

        this.recordSelectionChange(() -> this.selection.set(mask));
    }

    public Document getDocument()
    {
        return this.document;
    }

    public Color getMergedColor(int x, int y)
    {
        return this.document == null ? null : this.document.getColorAt(x, y);
    }

    public void setActiveLayer(int index)
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        if (this.document != null && index >= 0 && index < this.document.layers.size())
        {
            this.document.activeLayerIndex = index;
            this.pixels = this.document.layers.get(index).pixels;
            this.temporary = this.document.layers.get(index).texture;
        }
    }

    public Texture getTemporaryTexture()
    {
        if (this.document == null || this.document.layers.isEmpty())
        {
            return this.temporary;
        }

        Pixels flat = this.flattenLayers();
        if (flat != null)
        {
            if (this.temporaryFlat == null)
            {
                this.temporaryFlat = new Texture();
                this.temporaryFlat.setFilter(TextureFilter.NEAREST);
            }
            this.temporaryFlat.bind();
            this.temporaryFlat.updateTexture(flat);
            flat.delete();
            return this.temporaryFlat;
        }

        return this.temporary;
    }

    public Pixels getPixels()
    {
        return this.pixels;
    }

    public boolean isAlphaLockEnabled()
    {
        return Boolean.TRUE.equals(this.alphaLockSupplier.get());
    }

    /**
     * Alpha that the other visible layers give at a document pixel. Alpha lock lets the active
     * layer take paint up to this alpha, so paint can go on an empty layer above or below them.
     */
    public float getAlphaLockMask(int x, int y)
    {
        return this.document == null ? 0F : this.document.getAlphaAt(x, y, this.document.getActiveLayer());
    }

    public boolean isAlphaLocked(int x, int y, float alpha)
    {
        return this.isAlphaLockEnabled() && alpha <= 0F && this.getAlphaLockMask(x, y) <= 0F;
    }

    /**
     * Alpha of a pixel painted with alpha lock: the active layer never loses alpha, and only
     * gains it up to the alpha of the other visible layers.
     */
    public float getAlphaLockAlpha(int x, int y, float destination, float painted)
    {
        return Math.max(destination, Math.min(painted, this.getAlphaLockMask(x, y)));
    }

    /**
     * Move-tool offset of the active layer. Tools work in document/canvas coordinates, but the
     * layer's pixel buffer is indexed in layer-local space &mdash; subtract this offset to convert
     * a document coordinate into the active layer's buffer coordinate.
     */
    public int getActiveOffsetX()
    {
        TextureLayer layer = this.document == null ? null : this.document.getActiveLayer();

        return layer == null ? 0 : layer.offsetX;
    }

    public int getActiveOffsetY()
    {
        TextureLayer layer = this.document == null ? null : this.document.getActiveLayer();

        return layer == null ? 0 : layer.offsetY;
    }

    /** Screen X of a document pixel edge. */
    public double toScreenX(double x)
    {
        return this.scaleX.to(x - this.w / 2);
    }

    /** Screen Y of a document pixel edge. */
    public double toScreenY(double y)
    {
        return this.scaleY.to(y - this.h / 2);
    }

    public void paintBrush(TextureBrush brush, int x, int y)
    {
        int left = brush.getLeft();
        int right = brush.getRight();

        for (int dx = -left; dx <= right; dx++)
        {
            for (int dy = -left; dy <= right; dy++)
            {
                float strength = brush.getStrength(dx, dy);

                if (strength > 0F)
                {
                    this.paintPixel(x + dx, y + dy, strength);
                }
            }
        }
    }

    public long getBrushPreviewRevision()
    {
        return this.brushPreviewRevision + this.selection.getRevision();
    }

    public boolean canPreviewPixel(int x, int y)
    {
        if (!this.editing || this.pixels == null || x < 0 || y < 0 || x >= this.w || y >= this.h || !this.isInsideSelection(x, y))
        {
            return false;
        }

        int lx = x - this.getActiveOffsetX();
        int ly = y - this.getActiveOffsetY();

        if (lx < 0 || ly < 0 || lx >= this.pixels.width || ly >= this.pixels.height || this.isAlphaLocked(x, y, this.pixels.getColor(lx, ly).a))
        {
            return false;
        }

        return true;
    }

    public void paintPixel(int x, int y, float strength)
    {
        if (this.pixelsUndo == null || this.pixels == null || strength <= 0F || x < 0 || y < 0 || x >= this.w || y >= this.h)
        {
            return;
        }

        /* x,y are document coordinates: the selection is checked in document space, while the
         * active layer's buffer is indexed in layer-local space (shifted by the move-tool offset). */
        if (!this.isInsideSelection(x, y))
        {
            return;
        }

        int lx = x - this.getActiveOffsetX();
        int ly = y - this.getActiveOffsetY();

        if (lx < 0 || ly < 0 || lx >= this.pixels.width || ly >= this.pixels.height)
        {
            return;
        }

        if (!this.strokeBuildUp)
        {
            int index = this.pixels.toIndex(lx, ly);
            float previousStrength = this.strokeStrengths.getOrDefault(index, 0F);

            if (strength <= previousStrength)
            {
                return;
            }

            this.strokeStrengths.put(index, strength);
        }

        Color color = this.drawColor;

        if (this.strokeEraser)
        {
            float opacity = this.strokeEraserOpacity * strength;
            Color destination = opacity < 1F ? this.getStrokeDestination(lx, ly) : null;

            if (destination != null)
            {
                color = destination.copy();
                color.a = color.a * (1F - opacity);
            }
        }
        else
        {
            color = this.blendColorOver(this.getStrokeDestination(lx, ly), this.getWeightedStrokeColor(this.drawColor, strength));

            if (this.isAlphaLockEnabled())
            {
                Color destination = this.getStrokeDestination(lx, ly);
                float destinationAlpha = destination == null ? 0F : destination.a;

                if (this.isAlphaLocked(x, y, destinationAlpha))
                {
                    return;
                }

                color = color.copy();
                color.a = this.getAlphaLockAlpha(x, y, destinationAlpha, color.a);
            }
        }

        if (this.pixels.getColor(lx, ly).getARGBColor() != color.getARGBColor())
        {
            this.pixelsUndo.setColor(this.pixels, lx, ly, color);
            this.strokeChanged = true;
        }
    }

    /**
     * Pixel under the stroke: the color before the stroke started, unless the stroke builds up
     * over its own paint.
     */
    private Color getStrokeDestination(int lx, int ly)
    {
        Color original = this.strokeBuildUp ? null : this.pixelsUndo.getOriginalColor(this.pixels, lx, ly);

        return original == null ? this.pixels.getColor(lx, ly) : original;
    }

    public void beforeDocumentChange(Runnable callback)
    {
        this.beforeDocumentChange = callback;
    }

    public void externalHover(Supplier<Vector2i> hover)
    {
        this.externalHover = hover;
    }

    public boolean canEdit()
    {
        return this.editing && this.pixels != null && this.undoManager != null;
    }

    public boolean isStroking()
    {
        return this.pixelsUndo != null;
    }

    /**
     * Start a stroke on the active layer. Call {@link #setStrokeColor(Color)} or
     * {@link #setStrokeEraser(float)} before painting pixels.
     */
    public boolean beginStroke(boolean buildUp)
    {
        if (!this.canEdit() || this.pixelsUndo != null)
        {
            return false;
        }

        this.pixelsUndo = this.createPixelsUndo();
        this.strokeStrengths.clear();
        this.strokeBuildUp = buildUp;

        return true;
    }

    public void setStrokeColor(Color color)
    {
        this.drawColor.copy(color);
        this.strokeEraser = false;
    }

    public void setStrokeEraser(float opacity)
    {
        this.drawColor.set(0F, 0F, 0F, 0F);
        this.strokeEraser = true;
        this.strokeEraserOpacity = opacity;
    }

    public PixelsUndo createPixelsUndo()
    {
        PixelsUndo undo = new PixelsUndo();

        undo.layerIndex = this.document == null ? -1 : this.document.activeLayerIndex;

        return undo;
    }

    public void commitPixelsUndo(PixelsUndo undo)
    {
        if (!undo.pixels.isEmpty() && this.undoManager != null)
        {
            this.undoManager.pushUndo(undo);
            this.updateTexture();
            this.wasChanged();
        }
    }

    public void pushUndo(IUndo<Document> undo)
    {
        if (this.undoManager != null)
        {
            this.undoManager.pushUndo(undo);
        }
    }

    public void flushStroke()
    {
        if (this.strokeChanged)
        {
            this.updateTexture();
            this.wasChanged();
            this.strokeChanged = false;
        }
    }

    public void finishStroke()
    {
        this.flushStroke();

        if (this.pixelsUndo != null)
        {
            if (this.undoManager != null && !this.pixelsUndo.pixels.isEmpty())
            {
                this.undoManager.pushUndo(this.pixelsUndo);
            }

            this.pixelsUndo = null;
            this.strokeStrengths.clear();
        }
    }

    private Color getWeightedStrokeColor(Color source, float strength)
    {
        this.weightedStrokeColor.copy(source);
        this.weightedStrokeColor.a *= MathUtils.clamp(strength, 0F, 1F);

        return this.weightedStrokeColor;
    }

    private Color blendColorOver(Color destination, Color source)
    {
        float outA = source.a + destination.a * (1F - source.a);

        if (outA <= 0F)
        {
            this.blendedStrokeColor.set(0F, 0F, 0F, 0F);

            return this.blendedStrokeColor;
        }

        float outR = (source.r * source.a + destination.r * destination.a * (1F - source.a)) / outA;
        float outG = (source.g * source.a + destination.g * destination.a * (1F - source.a)) / outA;
        float outB = (source.b * source.a + destination.b * destination.a * (1F - source.a)) / outA;

        this.blendedStrokeColor.set(outR, outG, outB, outA);

        return this.blendedStrokeColor;
    }

    public void wasChanged()
    {}

    protected void paletteWasChanged()
    {}

    public boolean isEditing()
    {
        return this.editing;
    }

    public void setEditing(boolean editing)
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        this.editing = editing;

        this.toolbar.setVisible(editing);

        if (editing)
        {
            this.undoManager = new UndoManager<>(UNDO_HISTORY_LIMIT);
            this.undoManager.setCallback(this::handleUndo);
        }
        else
        {
            this.undoManager = null;
        }

        this.pixelsUndo = null;
    }

    private void handleUndo(IUndo<Document> undo, boolean redo)
    {
        if (this.document == null)
        {
            return;
        }

        if (undo instanceof PaletteUndo)
        {
            this.paletteWasChanged();

            return;
        }

        if (undo instanceof SelectionUndo)
        {
            return;
        }

        if (this.w != this.document.width || this.h != this.document.height)
        {
            this.setSize(this.document.width, this.document.height);
        }

        /* A structural undo (LayerStateUndo) may have rebuilt the layer list, invalidating the
         * cached active layer; re-sync it, refresh every layer's GPU texture and notify the UI. */
        if (this.document.layers.isEmpty())
        {
            this.pixels = null;
            this.temporary = null;
        }
        else
        {
            this.setActiveLayer(MathUtils.clamp(this.document.activeLayerIndex, 0, this.document.layers.size() - 1));
        }

        for (TextureLayer layer : this.document.layers)
        {
            layer.updateTexture();
        }

        this.wasChanged();
        this.layersChangedCallback.run();

        if (undo instanceof LayerStateUndo || (undo instanceof CompoundUndo && ((CompoundUndo<Document>) undo).has(LayerStateUndo.class)))
        {
            this.paletteWasChanged();
        }
    }

    public UIPixelsEditor layersChangedCallback(Runnable callback)
    {
        this.layersChangedCallback = callback != null ? callback : () -> {};

        return this;
    }

    /**
     * Runs a layer-management mutation and records it as a single undoable step by snapshotting the
     * document before and after. {@code mergeTag} (nullable) lets consecutive changes of the same
     * kind &mdash; e.g. an opacity drag &mdash; collapse into one undo entry.
     */
    public void recordLayerChange(String mergeTag, Runnable mutation)
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        if (this.undoManager == null || this.document == null)
        {
            mutation.run();

            return;
        }

        MapType before = this.document.toData();
        TextureSelection.State selectionBefore = this.selection.save();

        mutation.run();

        IUndo<Document> undo = new LayerStateUndo(before, this.document.toData(), mergeTag);
        TextureSelection.State selectionAfter = this.selection.save();

        if (!selectionBefore.equals(selectionAfter))
        {
            undo = new CompoundUndo<>(undo, new SelectionUndo(this.selection, selectionBefore, selectionAfter));
        }

        this.undoManager.pushUndo(undo);
    }

    public void recordPaletteChange(Runnable mutation)
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        if (this.document == null)
        {
            return;
        }

        MapType before = this.document.colorAnalysis.toData();

        mutation.run();

        MapType after = this.document.colorAnalysis.toData();

        if (!before.equals(after))
        {
            if (this.undoManager != null)
            {
                this.undoManager.pushUndo(new PaletteUndo(before, after));
            }

            this.paletteWasChanged();
        }
    }

    /**
     * Ctrl+C: copy the active layer's pixels to the clipboard as an image. With a selection, only the
     * selected region is copied (cropped to its bounding box, unselected pixels left transparent).
     * Falls back to the displayed pixels in viewer mode (no document). Hex-pixel copy lives on
     * Ctrl+Shift+C ({@link #copyPixel()}). Returns {@code false} when there is nothing to copy.
     */
    private boolean copyImage()
    {
        TextureLayer layer = this.document == null ? null : this.document.getActiveLayer();
        Pixels source = layer != null ? layer.pixels : this.pixels;

        if (source == null)
        {
            return false;
        }

        Pixels copy;
        int originX;
        int originY;

        if (this.hasSelection())
        {
            Vector2i origin = new Vector2i();

            copy = this.extractSelection(source, layer != null ? layer.offsetX : 0, layer != null ? layer.offsetY : 0, origin);

            if (copy == null)
            {
                return false;
            }

            originX = origin.x;
            originY = origin.y;
        }
        else
        {
            copy = source.createCopy(0, 0, source.width, source.height);
            /* The layer's pixel buffer top-left sits at its move offset in document space. */
            originX = layer != null ? layer.offsetX : 0;
            originY = layer != null ? layer.offsetY : 0;
        }

        ImageClipboard.copy(copy, originX, originY);
        copy.delete();
        UIUtils.playClick();

        return true;
    }

    /**
     * Ctrl+X / layers "cut": copy the selection (or the whole active layer when nothing is selected) to
     * the clipboard, then erase that region from the active layer (set transparent). The layer itself
     * stays. Recorded as one undo step.
     */
    public void cut()
    {
        TextureLayer layer = this.document == null ? null : this.document.getActiveLayer();

        if (layer == null || layer.pixels == null || !this.copyImage())
        {
            return;
        }

        this.recordLayerChange(null, () ->
        {
            Pixels pixels = layer.pixels;
            Color transparent = new Color(0F, 0F, 0F, 0F);
            boolean selection = this.hasSelection();
            int ox = layer.offsetX;
            int oy = layer.offsetY;

            for (int x = 0; x < pixels.width; x++)
            {
                for (int y = 0; y < pixels.height; y++)
                {
                    if (!selection || this.isInsideSelection(x + ox, y + oy))
                    {
                        pixels.setColor(x, y, transparent);
                    }
                }
            }

            layer.updateTexture();
            this.wasChanged();
        });
    }

    /**
     * Copy the merged (flattened) visible layers to the clipboard as an image, respecting the current
     * selection (only the selected region, cropped to its bounding box). No-op when there's nothing to
     * flatten.
     */
    public void copyMerged()
    {
        Pixels flat = this.flattenLayers();

        if (flat == null)
        {
            return;
        }

        if (this.hasSelection())
        {
            Vector2i origin = new Vector2i();
            Pixels cropped = this.extractSelection(flat, 0, 0, origin);

            if (cropped != null)
            {
                ImageClipboard.copy(cropped, origin.x, origin.y);
                cropped.delete();
                UIUtils.playClick();
            }
        }
        else
        {
            ImageClipboard.copy(flat, 0, 0);
            UIUtils.playClick();
        }

        flat.delete();
    }

    /**
     * Extract the current selection from a document-space {@code source} into a new Pixels cropped to
     * the selection's bounding box (unselected pixels left transparent). {@code offsetX/Y} map document
     * coordinates into the source (0 for a document-sized image; the layer's offset for a layer). When
     * non-null, {@code outOrigin} receives the document-space top-left of the cropped region so the
     * caller can preserve its on-canvas position on paste. Returns {@code null} when the selection is
     * empty.
     */
    private Pixels extractSelection(Pixels source, int offsetX, int offsetY, Vector2i outOrigin)
    {
        int w = this.document != null ? this.document.width : source.width;
        int h = this.document != null ? this.document.height : source.height;
        int minX = w, minY = h, maxX = -1, maxY = -1;

        for (int dx = 0; dx < w; dx++)
        {
            for (int dy = 0; dy < h; dy++)
            {
                if (this.isInsideSelection(dx, dy))
                {
                    if (dx < minX) minX = dx;
                    if (dy < minY) minY = dy;
                    if (dx > maxX) maxX = dx;
                    if (dy > maxY) maxY = dy;
                }
            }
        }

        if (maxX < minX || maxY < minY)
        {
            return null;
        }

        if (outOrigin != null)
        {
            outOrigin.set(minX, minY);
        }

        Pixels copy = Pixels.fromSize(maxX - minX + 1, maxY - minY + 1);

        for (int dx = minX; dx <= maxX; dx++)
        {
            for (int dy = minY; dy <= maxY; dy++)
            {
                if (!this.isInsideSelection(dx, dy))
                {
                    continue;
                }

                int lx = dx - offsetX;
                int ly = dy - offsetY;

                if (lx < 0 || ly < 0 || lx >= source.width || ly >= source.height)
                {
                    continue;
                }

                Color color = source.getColor(lx, ly);

                if (color != null)
                {
                    copy.setColor(dx - minX, dy - minY, color);
                }
            }
        }

        return copy;
    }

    /**
     * Ctrl+V (and the layers panel's "paste as layer"): paste a clipboard image as a new layer above
     * the active one. When the clipboard remembers where the image was copied from, it is placed back
     * at that on-canvas position; otherwise it is centered. Origin is clamped so the paste stays on
     * the canvas (a copy from a larger texture into a smaller one would otherwise land off-canvas).
     * No-op when the clipboard holds no image. Recorded as a single undo step; refreshes the layers list.
     */
    public void pasteImage()
    {
        if (this.document == null)
        {
            return;
        }

        Pixels pasted = ImageClipboard.paste();

        if (pasted == null)
        {
            return;
        }

        this.recordLayerChange(null, () ->
        {
            int w = this.document.width;
            int h = this.document.height;
            Pixels layerPixels = Pixels.fromSize(w, h);

            int px = ImageClipboard.hasOrigin() ? ImageClipboard.getOriginX() : (w - pasted.width) / 2;
            int py = ImageClipboard.hasOrigin() ? ImageClipboard.getOriginY() : (h - pasted.height) / 2;

            px = MathUtils.clamp(px, 0, Math.max(0, w - pasted.width));
            py = MathUtils.clamp(py, 0, Math.max(0, h - pasted.height));

            layerPixels.draw(pasted, px, py);
            layerPixels.rewindBuffer();

            int index = this.document.activeLayerIndex + 1;

            if (index < 0)
            {
                index = this.document.layers.size();
            }

            this.document.layers.add(index, new TextureLayer(UIKeys.TEXTURES_LAYERS_DEFAULT_NAME.format(String.valueOf(this.document.layers.size() + 1)).get(), layerPixels));
            this.setActiveLayer(index);
            this.selection.clear();
            this.wasChanged();
        });

        this.layersChangedCallback.run();

        pasted.delete();
        UIUtils.playClick();
    }

    private void copyPixel()
    {
        UIContext context = this.getContext();
        Vector2i pixel = this.externalHover == null || this.area.isInside(context) ? this.getHoverPixel(context.mouseX, context.mouseY) : this.externalHover.get();
        Color color = pixel == null ? null : this.getMergedColor(pixel.x, pixel.y);

        if (color != null)
        {
            Window.setClipboard(color.stringify());

            UIUtils.playClick();
        }
    }

    protected void updateTexture()
    {
        this.brushPreviewRevision++;
        TextureLayer active = this.document == null ? null : this.document.getActiveLayer();

        if (active != null)
        {
            active.updateTexture();
        }
    }

    public void undo()
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        if (this.undoManager != null && this.undoManager.undo(this.document))
        {
            UIUtils.playClick();
        }
    }

    public void redo()
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        if (this.undoManager != null && this.undoManager.redo(this.document))
        {
            UIUtils.playClick();
        }
    }

    public void deleteTexture()
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        if (this.document != null)
        {
            this.document.delete();
        }

        this.temporary = null;
        this.pixels = null;

        if (this.temporaryFlat != null)
        {
            this.temporaryFlat.delete();
            this.temporaryFlat = null;
        }

        this.selection.delete();
    }

    /**
     * Adopt {@code document} as the edited model, disposing whatever was open before. The active
     * layer's pixels/texture are cached for the painting hot-path and the canvas is sized to it.
     */
    public void setDocument(Document document)
    {
        this.deleteTexture();
        this.setEditing(false);

        this.document = document;

        if (document != null && !document.layers.isEmpty())
        {
            this.setActiveLayer(MathUtils.clamp(document.activeLayerIndex < 0 ? 0 : document.activeLayerIndex, 0, document.layers.size() - 1));
            this.setSize(document.width, document.height);
        }
    }

    @Override
    public void setSize(int w, int h)
    {
        this.setSize(w, h, false);
    }

    public void setSize(int w, int h, boolean scale)
    {
        this.beforeDocumentChange.run();
        this.finishStroke();

        super.setSize(w, h);

        this.selection.resize(w, h);

        if (this.document != null)
        {
            this.document.resize(w, h, scale);

            TextureLayer active = this.document.getActiveLayer();

            if (active != null)
            {
                this.pixels = active.pixels;
                this.temporary = active.texture;
            }
        }

        this.brushPreviewRevision++;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.editing && context.mouseButton == 1 && this.area.isInside(context) && this.tools != null && this.tools.engageSecondary())
        {
            /* The right mouse button temporarily switches to the active tool's secondary tool
             * (the brush's eraser) and runs it as a regular left button drag until release. */
            this.secondaryTool = true;
            this.dragging = true;
            this.mouse = 0;
            this.lastX = context.mouseX;
            this.lastY = context.mouseY;

            this.startDragging(context);

            return true;
        }

        if (this.area.isInside(context) && this.isMouseButtonAllowed(context.mouseButton))
        {
            ITextureTool tool = this.getActiveTool();

            this.dragging = true;
            this.mouse = context.mouseButton;

            this.lastX = context.mouseX;
            this.lastY = context.mouseY;

            if (this.mouse == 0 && Window.isCtrlPressed() && (tool == null || tool.allowsCtrlPan()))
            {
                this.mouse = 2;
            }

            this.startDragging(context);

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected void startDragging(UIContext context)
    {
        super.startDragging(context);

        ITextureTool tool = this.getActiveTool();

        if (!this.editing || this.mouse != 0 || tool == null || this.isStroking())
        {
            return;
        }

        this.gestureTool = tool;
        tool.begin(this, this.getHoverPixel(context.mouseX, context.mouseY));
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.gestureTool != null)
        {
            this.gestureTool.end(this, this.getHoverPixel(context.mouseX, context.mouseY));
            this.gestureTool = null;
        }

        if (this.secondaryTool)
        {
            this.secondaryTool = false;
            this.tools.releaseSecondary();
        }

        return super.subMouseReleased(context);
    }

    @Override
    protected void renderBackground(UIContext context)
    {}

    @Override
    protected void renderCanvasFrame(UIContext context)
    {
        int x = -this.w / 2;
        int y = -this.h / 2;
        Area area = this.calculate(x, y, x + this.w, y + this.h);

        if (!this.editing)
        {
            Texture texture = this.getRenderTexture(context);
            context.batcher.fullTexturedBox(texture, area.x, area.y, area.w, area.h);
        }
        else if (this.document != null)
        {
            for (TextureLayer layer : this.document.layers)
            {
                if (layer.visible && layer.texture != null)
                {
                    /* Shift the layer quad by its pixel offset (move tool); the canvas clip keeps it
                     * within the editor, and flattening crops it to the document bounds. */
                    Area layerArea = this.calculate(x + layer.offsetX, y + layer.offsetY, x + layer.offsetX + this.w, y + layer.offsetY + this.h);
                    int color = Colors.setA(Colors.WHITE, layer.opacity);
                    context.batcher.texturedBox(layer.texture, color, layerArea.x, layerArea.y, layerArea.w, layerArea.h, 0, 0, layer.texture.width, layer.texture.height, layer.texture.width, layer.texture.height);
                }
            }
        }

        this.renderCanvasOverlay(context);

        Vector2i hover = this.getHoverPixel(context.mouseX, context.mouseY);
        ITextureTool previewTool = this.gestureTool != null ? this.gestureTool : this.getActiveTool();

        if (previewTool != null)
        {
            previewTool.renderPreview(this, context, hover);
        }

        if (this.selection.isVisible())
        {
            /* calculate() returns a shared Area that the layer loop above overwrote with the
             * last layer's offset, so the document area has to be calculated again */
            Area selectionArea = this.calculate(x, y, x + this.w, y + this.h);

            context.batcher.clip(this.area, context);
            this.selection.render(context, selectionArea.x, selectionArea.y, selectionArea.w, selectionArea.h);
            context.batcher.unclip(context);
        }

        if (this.editing && this.dragging && this.mouse == 0 && this.gestureTool != null && (this.lastX != context.mouseX || this.lastY != context.mouseY))
        {
            this.gestureTool.drag(this, this.getHoverPixel(this.lastX, this.lastY), hover);

            this.lastX = context.mouseX;
            this.lastY = context.mouseY;
        }
    }

    protected void renderCanvasOverlay(UIContext context)
    {}

    public Pixels flattenLayers()
    {
        return this.document == null ? null : this.document.flatten();
    }

    protected Texture getRenderTexture(UIContext context)
    {
        if (this.document == null || this.document.layers.isEmpty() || this.editing)
        {
            return this.temporary;
        }

        return this.getTemporaryTexture();
    }

    @Override
    protected void renderCheckboard(UIContext context, Area area)
    {
        int brightness = (int) (this.backgroundSupplier.get() * 255);
        int color = Colors.setA(brightness << 16 | brightness << 8 | brightness, 1F);

        context.batcher.iconArea(Icons.CHECKBOARD, color, area.x, area.y, area.w, area.h);
    }

    @Override
    protected void renderForeground(UIContext context)
    {
        super.renderForeground(context);
    }

}
