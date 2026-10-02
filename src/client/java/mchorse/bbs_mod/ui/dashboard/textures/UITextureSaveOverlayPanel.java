package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIFileLinkList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UILinkFolderTree;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.resources.GifFrames;

import java.util.function.Predicate;

public class UITextureSaveOverlayPanel extends UIOverlayPanel
{
    private static final int PAD = UIConstants.SCROLL_PADDING;
    private static final int GAP = UIConstants.MARGIN;
    private static final int TREE = 160;

    public UILinkFolderTree tree;
    public UIFileLinkList picker;
    public UITextbox filename;
    public UIButton save;

    private final Predicate<Link> saveCallback;

    public UITextureSaveOverlayPanel(Link current, Predicate<Link> saveCallback)
    {
        super(UIKeys.TEXTURES_SAVE_AS);

        this.saveCallback = saveCallback;

        this.tree = new UILinkFolderTree((link) ->
        {
            if (!UILinkFolderTree.sameFolder(this.picker.path, link))
            {
                this.picker.setPath(link, false);
            }
        });
        this.tree.fileCallback = (link) ->
        {
            this.picker.setPath(link.parent(), false);
            this.filename.setText(StringUtils.fileName(link.path).replace("/", ""));
            this.filename.textbox.selectFilename();
        };
        this.tree.rebuild(Link.ASSETS);
        this.tree.background();

        this.picker = new UIFileLinkList((link) ->
        {
            String name = StringUtils.fileName(link.path).replace("/", "");

            this.filename.setText(name);
            this.filename.textbox.selectFilename();
        })
        {
            @Override
            public void setPath(Link folder, boolean fastForward)
            {
                super.setPath(folder, fastForward);
                UITextureSaveOverlayPanel.this.tree.selectPath(this.path);
            }
        };
        this.picker.filter((l) -> l.path.endsWith("/") || l.path.endsWith(".png") || GifFrames.isGif(l)).parentEntry(false).cancelScrolling();
        this.picker.background();
        this.picker.context((menu) ->
        {
            UIFileLinkList.FileLink hover = this.picker.getHoverLink(this.getContext());

            if (hover != null)
            {
                this.tree.favoriteMenu(menu, hover.link);
            }
        });

        this.filename = new UITextbox(1000, null);
        this.save = new UIButton(UIKeys.GENERAL_SAVE, (b) -> this.save());

        this.layout();

        String name = current == null ? "" : StringUtils.fileName(current.path).replace("/", "");

        if (name.isEmpty())
        {
            name = "texture.png";
        }

        this.filename.setText(name);

        Link folder = current != null && Link.isAssets(current) ? current.parent() : Link.assets("");

        this.picker.setPath(folder, false);

        this.keys().ignoreFocus().register(Keys.CONFIRM, this::save);
    }

    private void layout()
    {
        int rightX = PAD + TREE + GAP;
        int rightW = -(PAD * 2 + TREE + GAP);

        int field = UIConstants.CONTROL_HEIGHT;

        this.tree.relative(this.content).x(PAD).y(PAD).w(TREE).h(1F, -PAD * 2);
        this.save.relative(this.content).x(rightX).y(1F, -PAD).w(1F, rightW).h(field).anchorY(1F);
        this.filename.relative(this.content).x(rightX).y(1F, -(PAD + field + GAP)).w(1F, rightW).h(field).anchorY(1F);
        this.picker.relative(this.content).x(rightX).y(PAD).w(1F, rightW).hTo(this.filename.area, -GAP);

        this.content.add(this.save, this.filename, this.tree, this.picker);
    }

    @Override
    public void applyDefaultSize()
    {
        this.wh(0.6F, 0.75F);
    }

    @Override
    protected void onAdd(UIElement parent)
    {
        super.onAdd(parent);

        this.getContext().focus(this.filename);
        this.filename.textbox.selectFilename();
    }

    private void save()
    {
        String name = this.filename.getText().trim();

        if (name.isEmpty())
        {
            return;
        }

        if (!name.endsWith(".png"))
        {
            name += ".png";
        }

        Link folder = this.picker.path;

        if (folder == null || folder.source.isEmpty())
        {
            folder = Link.assets("");
        }

        Link link = folder.combine(name);

        if (this.saveCallback != null && this.saveCallback.test(link))
        {
            this.close();
        }
    }
}
