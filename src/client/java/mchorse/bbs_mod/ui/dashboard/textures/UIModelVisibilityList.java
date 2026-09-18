package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.cubic.render.IModelRenderPass;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public class UIModelVisibilityList extends UIList<UIModelVisibilityList.Row> implements IModelRenderPass
{
    private final Runnable changed;
    private final List<Row> roots = new ArrayList<>();
    private final Map<Object, Row> rows = new IdentityHashMap<>();
    private Row lastPainted;

    public UIModelVisibilityList(Runnable changed)
    {
        super(null);

        this.changed = changed;
        this.callback = (selection) -> this.clickRow(selection.get(0));
        this.scroll.scrollItemSize = 16;
        this.background();
        this.tooltip(UIKeys.TEXTURES_MODEL_PARTS_HINT);
        this.context((menu) -> menu.action(Icons.VISIBLE, UIKeys.TEXTURES_MODEL_SHOW_ALL, this::showAll));
    }

    public void setModel(ModelInstance instance)
    {
        this.roots.clear();
        this.rows.clear();
        this.lastPainted = null;

        if (instance != null && instance.model instanceof Model model)
        {
            for (ModelGroup group : model.topGroups)
            {
                this.addGroup(group, null);
            }
        }
        else if (instance != null && instance.model instanceof BOBJModel model)
        {
            for (BOBJBone bone : model.getArmature().orderedBones)
            {
                this.addBone(bone);
            }

            for (BOBJModelVAO vao : model.getVaos())
            {
                this.addRow(vao.data.mesh, IKey.constant(vao.data.mesh.name), Icons.TRIANGLE, this.rows.get(this.getMeshParent(vao)));
            }
        }

        this.removeEmptyGroups(this.roots);
        this.fill();
        this.scroll.setScroll(0);
    }

    private void removeEmptyGroups(List<Row> rows)
    {
        rows.removeIf((row) ->
        {
            this.removeEmptyGroups(row.children);

            if (row.isGroup() && row.children.isEmpty())
            {
                this.rows.remove(row.part);

                return true;
            }

            return false;
        });
    }

    private void addGroup(ModelGroup group, Row parent)
    {
        Row row = this.addRow(group, IKey.constant(group.id), Icons.POSE, parent);

        for (int i = 0; i < group.cubes.size(); i++)
        {
            this.addRow(group.cubes.get(i), IKey.comp(List.of(UIKeys.MODEL_EDITOR_MODEL_CUBE, IKey.constant(" #" + i))), Icons.BLOCK, row);
        }

        for (int i = 0; i < group.meshes.size(); i++)
        {
            ModelMesh mesh = group.meshes.get(i);
            String material = mesh.material == null || mesh.material.isEmpty() ? "" : " (" + mesh.material + ")";

            this.addRow(mesh, IKey.comp(List.of(UIKeys.MODEL_EDITOR_MODEL_MESH, IKey.constant(" #" + i + material))), Icons.TRIANGLE, row);
        }

        for (ModelGroup child : group.children)
        {
            this.addGroup(child, row);
        }
    }

    private Row addBone(BOBJBone bone)
    {
        Row row = this.rows.get(bone);

        if (row == null)
        {
            row = this.addRow(bone, IKey.constant(bone.name), Icons.POSE, bone.parentBone == null ? null : this.addBone(bone.parentBone));
        }

        return row;
    }

    private BOBJBone getMeshParent(BOBJModelVAO vao)
    {
        BOBJBone common = null;

        for (int i = 0; i < vao.data.boneIndexData.length; i++)
        {
            if (vao.data.weightData[i] <= 0F || vao.data.boneIndexData[i] < 0)
            {
                continue;
            }

            BOBJBone bone = vao.armature.orderedBones.get(vao.data.boneIndexData[i]);

            if (common == null)
            {
                common = bone;
            }

            while (common != null)
            {
                BOBJBone ancestor = bone;

                while (ancestor != null && ancestor != common)
                {
                    ancestor = ancestor.parentBone;
                }

                if (ancestor != null)
                {
                    break;
                }

                common = common.parentBone;
            }

            if (common == null)
            {
                return null;
            }
        }

        return common;
    }

    private Row addRow(Object part, IKey label, Icon icon, Row parent)
    {
        Row row = new Row(part, label, icon, parent);

        (parent == null ? this.roots : parent.children).add(row);
        this.rows.put(part, row);

        return row;
    }

    @Override
    public boolean isVisible(Object part)
    {
        Row row = this.rows.get(part);

        return row == null || row.isGroup() || row.visible;
    }

    public boolean hasHiddenParts()
    {
        for (Row row : this.roots)
        {
            if (row.hasHiddenParts())
            {
                return true;
            }
        }

        return false;
    }

    public void showAll()
    {
        this.setAllVisible(true);
    }

    public void toggleAll()
    {
        this.setAllVisible(this.hasHiddenParts());
    }

    public void setLastPaintedPart(Object part)
    {
        Row row = this.rows.get(part);

        if (row != null && !row.isGroup())
        {
            this.lastPainted = row;
        }
    }

    public void toggleIsolation()
    {
        if (this.lastPainted == null)
        {
            return;
        }

        boolean isolated = this.lastPainted.visible;

        for (Row row : this.rows.values())
        {
            if (!row.isGroup() && row != this.lastPainted && row.visible)
            {
                isolated = false;

                break;
            }
        }

        for (Row row : this.rows.values())
        {
            row.visible = row.isGroup() || isolated || row == this.lastPainted;
        }

        this.changed.run();
    }

    private void setAllVisible(boolean visible)
    {
        for (Row row : this.roots)
        {
            row.setPartsVisible(visible);
        }

        this.changed.run();
    }

    private void clickRow(Row row)
    {
        if (this.getContext().mouseX >= this.eyeX() - 2 || row.children.isEmpty())
        {
            if (!row.hasParts())
            {
                return;
            }

            row.setPartsVisible(row.hasHiddenParts());
            this.changed.run();
        }
        else
        {
            row.collapsed = !row.collapsed;
            this.fill();
            this.setCurrent(row);
        }

        UIUtils.playClick();
    }

    private void fill()
    {
        this.clear();

        for (Row row : this.roots)
        {
            this.fillRow(row);
        }

        this.update();
    }

    private void fillRow(Row row)
    {
        this.add(row);

        if (!row.collapsed)
        {
            for (Row child : row.children)
            {
                this.fillRow(child);
            }
        }
    }

    private int eyeX()
    {
        return this.area.ex() - this.scroll.getScrollbarWidth() - 18;
    }

    @Override
    protected void renderElementPart(UIContext context, Row row, int i, int x, int y, boolean hover, boolean selected)
    {
        boolean visible = !row.hasHiddenParts();
        int color = visible ? Colors.WHITE : Colors.GRAY;
        int depth = row.depth * 10;
        int textX = Math.min(x + depth + 20, this.eyeX() - 20);
        int middle = y + this.scroll.scrollItemSize / 2;
        Icon icon = row.children.isEmpty() ? row.icon : row.collapsed ? Icons.RIGHTLOAD : Icons.DOWNLOAD;
        String label = context.batcher.getFont().limitToWidth(row.label.get(), Math.max(0, this.eyeX() - textX - 4));

        context.batcher.icon(icon, color, textX - 18, middle, 0F, 0.5F);
        context.batcher.textShadow(label, textX, middle - context.batcher.getFont().getHeight() / 2, color);

        if (row.hasParts())
        {
            context.batcher.icon(visible ? Icons.VISIBLE : Icons.INVISIBLE, color, this.eyeX(), middle, 0F, 0.5F);
        }
    }

    public static class Row
    {
        private final Object part;
        private final IKey label;
        private final Icon icon;
        private final int depth;
        private final List<Row> children = new ArrayList<>();
        private boolean visible = true;
        private boolean collapsed;

        private Row(Object part, IKey label, Icon icon, Row parent)
        {
            this.part = part;
            this.label = label;
            this.icon = icon;
            this.depth = parent == null ? 0 : parent.depth + 1;
        }

        private boolean isGroup()
        {
            return this.part instanceof ModelGroup || this.part instanceof BOBJBone;
        }

        private boolean hasParts()
        {
            if (!this.isGroup())
            {
                return true;
            }

            for (Row child : this.children)
            {
                if (child.hasParts())
                {
                    return true;
                }
            }

            return false;
        }

        private boolean hasHiddenParts()
        {
            if (!this.isGroup())
            {
                return !this.visible;
            }

            for (Row child : this.children)
            {
                if (child.hasHiddenParts())
                {
                    return true;
                }
            }

            return false;
        }

        private void setPartsVisible(boolean visible)
        {
            this.visible = this.isGroup() || visible;

            for (Row child : this.children)
            {
                child.setPartsVisible(visible);
            }
        }
    }
}
