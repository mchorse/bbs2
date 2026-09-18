package mchorse.bbs_mod.ui.dashboard.textures.layers;

import mchorse.bbs_mod.graphics.window.ImageClipboard;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.data.TextureLayer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.context.UICrudContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.resources.Pixels;

public class UILayerList extends UIList<TextureLayer>
{
    private final UILayersPanel panel;

    public UILayerList(UILayersPanel panel)
    {
        super(null);

        this.panel = panel;
        this.callback = (selection) -> this.panel.selectLayer(selection.get(0));
        this.sorting().cancelScrolling();
        this.actions.action((layer) -> layer.visible ? Icons.VISIBLE : Icons.INVISIBLE, UIKeys.DASHBOARD_CONTEXT_TOGGLE_VISIBILITY, UIConstants.MARGIN, this::toggleVisibility);
        this.context(this::createContextMenu);
    }

    private void toggleVisibility(TextureLayer layer)
    {
        this.panel.currentEditor.recordLayerChange(null, () ->
        {
            layer.visible = !layer.visible;
            this.panel.currentEditor.dirty();
        });
    }

    @Override
    protected String elementToString(UIContext context, int i, TextureLayer layer)
    {
        return layer.name;
    }

    @Override
    protected void handleSwap(int from, int to)
    {
        Document document = this.panel.currentEditor.getDocument();
        TextureLayer active = document.getActiveLayer();
        TextureLayer layer = this.list.get(from);
        int fromIndex = document.layers.indexOf(layer);
        int toIndex = document.layers.indexOf(this.list.get(to));

        this.panel.currentEditor.recordLayerChange(null, () ->
        {
            document.layers.remove(fromIndex);
            document.layers.add(toIndex, layer);
            this.panel.currentEditor.setActiveLayer(document.layers.indexOf(active));
            this.panel.currentEditor.dirty();
        });
        this.panel.updateLayers();
    }

    private void createContextMenu(ContextMenuManager menu)
    {
        if (this.panel.currentEditor == null)
        {
            return;
        }

        int row = this.getIndexAtCursor(this.getContext());

        if (!this.exists(row))
        {
            return;
        }

        TextureLayer layer = this.list.get(row);
        int index = this.panel.currentEditor.getDocument().layers.indexOf(layer);

        if (index < 0)
        {
            return;
        }

        boolean canMoveUp = index < this.panel.currentEditor.getDocument().layers.size() - 1;
        boolean canMoveDown = index > 0;
        boolean canDelete = this.panel.currentEditor.getDocument().layers.size() > 1;
        UISimpleBarContextMenu bar = new UISimpleBarContextMenu();
        UICrudContextMenu crud = UICrudContextMenu.attach(bar).dupe(UIKeys.TEXTURES_LAYERS_CONTEXT_DUPE, () -> this.panel.currentEditor.recordLayerChange(null, () ->
        {
            Pixels newPixels = Pixels.fromSize(layer.pixels.width, layer.pixels.height);

            newPixels.draw(layer.pixels, 0, 0);

            TextureLayer duplicatedLayer = new TextureLayer(UIKeys.TEXTURES_LAYERS_DUPE_SUFFIX.format(layer.name).get(), newPixels);

            this.panel.currentEditor.getDocument().layers.add(index + 1, duplicatedLayer);
            this.panel.currentEditor.setActiveLayer(index + 1);
            this.panel.updateLayers();
            this.panel.currentEditor.dirty();
        }));

        if (canDelete)
        {
            crud.remove(UIKeys.TEXTURES_LAYERS_CONTEXT_REMOVE, () -> this.panel.currentEditor.recordLayerChange(null, () ->
            {
                this.panel.currentEditor.getDocument().layers.remove(index);
                layer.delete();

                if (this.panel.currentEditor.getDocument().activeLayerIndex >= this.panel.currentEditor.getDocument().layers.size())
                {
                    this.panel.currentEditor.getDocument().activeLayerIndex = this.panel.currentEditor.getDocument().layers.size() - 1;
                }

                this.panel.currentEditor.setActiveLayer(this.panel.currentEditor.getDocument().activeLayerIndex);
                this.panel.updateLayers();
                this.panel.currentEditor.dirty();
            }));
        }

        bar.icon(Icons.COPY, () ->
        {
            ImageClipboard.copy(layer.pixels, layer.offsetX, layer.offsetY);
            UIUtils.playClick();
        }).tooltip(UIKeys.TEXTURES_LAYERS_CONTEXT_COPY);

        if (ImageClipboard.hasImage())
        {
            bar.icon(Icons.PASTE, () ->
            {
                this.panel.selectLayer(layer);
                this.panel.currentEditor.pasteImage();
            }).tooltip(UIKeys.TEXTURES_LAYERS_CONTEXT_PASTE);
        }

        menu.custom(bar);

        menu.action(Icons.IMAGE, UIKeys.TEXTURES_LAYERS_CONTEXT_COPY_MERGED, () -> this.panel.currentEditor.copyMerged());
        menu.action(Icons.CUT, UIKeys.TEXTURES_LAYERS_CONTEXT_CUT, () ->
        {
            this.panel.selectLayer(layer);
            this.panel.currentEditor.cut();
        });

        menu.action(Icons.EDIT, UIKeys.TEXTURES_LAYERS_CONTEXT_RENAME, () ->
        {
            UIPromptOverlayPanel prompt = new UIPromptOverlayPanel(UIKeys.TEXTURES_LAYERS_RENAME_TITLE, UIKeys.TEXTURES_LAYERS_RENAME_MESSAGE, (str) ->
            {
                if (!str.trim().isEmpty())
                {
                    this.panel.currentEditor.recordLayerChange(null, () ->
                    {
                        layer.name = str.trim();
                        this.panel.currentEditor.dirty();
                    });
                }
            });
            prompt.text.setText(layer.name);
            prompt.text.textbox.moveCursorToEnd();
            UIOverlay.addOverlay(this.getContext(), prompt);
        });

        menu.action(Icons.OUTLINE, UIKeys.TEXTURES_LAYERS_CONTEXT_SELECT, () ->
        {
            this.panel.currentEditor.setActiveLayer(index);
            this.panel.currentEditor.selectLayerBounds();
            this.panel.updateLayers();
            this.panel.currentEditor.dirty();
        });

        if (canMoveUp)
        {
            menu.action(Icons.MOVE_UP, UIKeys.TEXTURES_LAYERS_CONTEXT_MOVE_UP, () -> this.panel.currentEditor.recordLayerChange(null, () ->
            {
                TextureLayer current = this.panel.currentEditor.getDocument().layers.remove(index);
                this.panel.currentEditor.getDocument().layers.add(index + 1, current);

                if (this.panel.currentEditor.getDocument().activeLayerIndex == index)
                {
                    this.panel.currentEditor.getDocument().activeLayerIndex++;
                }
                else if (this.panel.currentEditor.getDocument().activeLayerIndex == index + 1)
                {
                    this.panel.currentEditor.getDocument().activeLayerIndex--;
                }

                this.panel.currentEditor.setActiveLayer(this.panel.currentEditor.getDocument().activeLayerIndex);
                this.panel.updateLayers();
                this.panel.currentEditor.dirty();
            }));
        }

        if (canMoveDown)
        {
            menu.action(Icons.MOVE_DOWN, UIKeys.TEXTURES_LAYERS_CONTEXT_MOVE_DOWN, () -> this.panel.currentEditor.recordLayerChange(null, () ->
            {
                TextureLayer current = this.panel.currentEditor.getDocument().layers.remove(index);

                this.panel.currentEditor.getDocument().layers.add(index - 1, current);

                if (this.panel.currentEditor.getDocument().activeLayerIndex == index)
                {
                    this.panel.currentEditor.getDocument().activeLayerIndex--;
                }
                else if (this.panel.currentEditor.getDocument().activeLayerIndex == index - 1)
                {
                    this.panel.currentEditor.getDocument().activeLayerIndex++;
                }

                this.panel.currentEditor.setActiveLayer(this.panel.currentEditor.getDocument().activeLayerIndex);
                this.panel.updateLayers();
                this.panel.currentEditor.dirty();
            }));

            menu.action(Icons.DOWNLOAD, UIKeys.TEXTURES_LAYERS_CONTEXT_MERGE_DOWN, () -> this.panel.currentEditor.recordLayerChange(null, () ->
            {
                Document document = this.panel.currentEditor.getDocument();
                TextureLayer current = document.layers.get(index);
                TextureLayer below = document.layers.get(index - 1);

                Pixels merged = Pixels.fromSize(document.width, document.height);

                merged.draw(below.pixels, below.offsetX, below.offsetY, below.opacity);
                merged.draw(current.pixels, current.offsetX, current.offsetY, current.opacity);

                TextureLayer mergedLayer = new TextureLayer(below.name, merged);

                document.layers.remove(index);
                current.delete();
                document.layers.remove(index - 1);
                below.delete();
                document.layers.add(index - 1, mergedLayer);

                this.panel.currentEditor.setActiveLayer(index - 1);
                this.panel.updateLayers();
                this.panel.currentEditor.dirty();
            }));
        }
    }
}
