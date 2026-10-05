package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.utils.CollectionUtils;

import mchorse.bbs_mod.BBSColors;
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
                this.addRow(vao.data.mesh, IKey.constant(vao.data.mesh.name), this.rows.get(this.getMeshParent(vao)));
                this.markVisibilityBones(vao);
            }
        }

        this.removeUnnecessaryGroups(this.roots);
        this.fill();
        this.scroll.setScroll(0);
    }

    private void removeUnnecessaryGroups(List<Row> rows)
    {
        List<Row> retained = new ArrayList<>();

        for (Row row : rows)
        {
            boolean keep = row.hasDirectParts();

            this.removeUnnecessaryGroups(row.children);

            if (keep)
            {
                retained.add(row);
            }
            else
            {
                this.rows.remove(row.part);
                retained.addAll(row.children);
            }
        }

        rows.clear();
        rows.addAll(retained);
    }

    private void addGroup(ModelGroup group, Row parent)
    {
        Row row = this.addRow(group, IKey.constant(group.id), parent);

        for (int i = 0; i < group.cubes.size(); i++)
        {
            this.addRow(group.cubes.get(i), IKey.comp(CollectionUtils.immutableList(UIKeys.MODEL_EDITOR_MODEL_CUBE, IKey.constant(" #" + i))), row);
        }

        for (int i = 0; i < group.meshes.size(); i++)
        {
            ModelMesh mesh = group.meshes.get(i);
            String material = mesh.material == null || mesh.material.isEmpty() ? "" : " (" + mesh.material + ")";

            this.addRow(mesh, IKey.comp(CollectionUtils.immutableList(UIKeys.MODEL_EDITOR_MODEL_MESH, IKey.constant(" #" + i + material))), row);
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
            row = this.addRow(bone, IKey.constant(bone.name), bone.parentBone == null ? null : this.addBone(bone.parentBone));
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

    private void markVisibilityBones(BOBJModelVAO vao)
    {
        for (int i = 0; i < vao.data.weightData.length; i += 4)
        {
            float maxWeight = 0F;
            int boneIndex = -1;

            for (int j = 0; j < 4; j++)
            {
                float weight = vao.data.weightData[i + j];

                if (weight > maxWeight)
                {
                    maxWeight = weight;
                    boneIndex = vao.data.boneIndexData[i + j];
                }
            }

            if (boneIndex >= 0)
            {
                this.addBone(vao.armature.orderedBones.get(boneIndex)).controlsVisibility = true;
            }
        }
    }

    private Row addRow(Object part, IKey label, Row parent)
    {
        Row row = new Row(part, label);

        (parent == null ? this.roots : parent.children).add(row);
        this.rows.put(part, row);

        return row;
    }

    @Override
    public boolean isVisible(Object part)
    {
        Row row = this.rows.get(part);

        return row == null || row.visible;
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

    public void hidePart(Object part)
    {
        Row row = this.rows.get(part);

        if (row != null && !row.isGroup() && row.visible)
        {
            row.visible = false;
            this.changed.run();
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
        if (!row.hasParts())
        {
            return;
        }

        row.setPartsVisible(row.hasHiddenParts());
        this.changed.run();
        UIUtils.playClick();
    }

    private void fill()
    {
        this.clear();

        for (Row row : this.roots)
        {
            this.fillRow(row, 0);
        }

        this.update();
    }

    private void fillRow(Row row, int depth)
    {
        row.depth = depth;
        this.add(row);

        for (Row child : row.children)
        {
            this.fillRow(child, depth + 1);
        }
    }

    private int eyeX()
    {
        return this.area.ex() - this.scroll.getScrollbarWidth() - 18;
    }

    @Override
    public void render(UIContext context)
    {
        this.area.render(context.batcher, BBSColors.a25());

        super.render(context);
    }

    @Override
    protected void renderElementPart(UIContext context, Row row, int i, int x, int y, boolean hover, boolean selected)
    {
        boolean visible = !row.hasHiddenParts();
        int color = visible ? Colors.WHITE : Colors.GRAY;
        int depth = row.depth * 10;
        int textX = Math.min(x + depth + 4, this.eyeX() - 20);
        int middle = y + this.scroll.scrollItemSize / 2;
        String label = context.batcher.getFont().limitToWidth(row.label.get(), Math.max(0, this.eyeX() - textX - 4));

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
        private final List<Row> children = new ArrayList<>();
        private int depth;
        private boolean controlsVisibility;
        private boolean visible = true;

        private Row(Object part, IKey label)
        {
            this.part = part;
            this.label = label;
            this.controlsVisibility = !this.isGroup();
        }

        private boolean isGroup()
        {
            return this.part instanceof ModelGroup || this.part instanceof BOBJBone;
        }

        private boolean hasParts()
        {
            if (this.controlsVisibility)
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

        private boolean hasDirectParts()
        {
            if (this.controlsVisibility)
            {
                return true;
            }

            for (Row child : this.children)
            {
                if (!child.isGroup())
                {
                    return true;
                }
            }

            return false;
        }

        private boolean hasHiddenParts()
        {
            if (this.controlsVisibility && !this.visible)
            {
                return true;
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
            this.visible = !this.controlsVisibility || visible;

            for (Row child : this.children)
            {
                child.setPartsVisible(visible);
            }
        }
    }
}
