package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.UIConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * The bone list the model form panels (IK, physics, constraints) are built around: the styled
 * single-selection list plus the bookkeeping that always travelled with it &mdash; filling from
 * the edited model, resolving the form's preset group, and opening the searchable picker their
 * target buttons use.
 *
 * <p>Each panel wires only what is actually its own: the selection callback, the preset context
 * menu (every panel has its own manager and lang keys) and where the list sits in the layout.</p>
 */
public class UIModelBoneList extends UIStringList
{
    /** Rows the list shows before it scrolls; it grows past this when the panel has room. */
    public static final int ROWS = 8;

    private String presetGroup = "";

    /**
     * @param callback receives the selected bone, or an empty string when nothing is selected
     */
    public UIModelBoneList(Consumer<String> callback)
    {
        super((l) -> callback.accept(l.isEmpty() ? "" : l.get(0)));

        this.background().cancelScrolling().h(UIConstants.LIST_ITEM_HEIGHT * ROWS);
    }

    /** The bones of the last {@link #setModel} fill &mdash; empty when there is no model. */
    public List<String> getBones()
    {
        return this.getList();
    }

    /** Whether the given bone is one this list offers (an empty name never is). */
    public boolean has(String bone)
    {
        return bone != null && !bone.isEmpty() && this.getBones().contains(bone);
    }

    /** The first bone, or an empty string when the model has none. */
    public String getFirstBone()
    {
        return this.getBones().isEmpty() ? "" : this.getBones().get(0);
    }

    /** The group the edited form's per-bone presets are saved under. */
    public String getPresetGroup()
    {
        return this.presetGroup;
    }

    /**
     * Refill for a newly edited form: the bones arrive in hierarchy order with indented display
     * names and the model's hidden ones dropped. Returns whether the form has a model to edit at
     * all &mdash; the panels disable their fields when it hasn't.
     */
    public boolean setModel(ModelForm form, ModelInstance model)
    {
        this.presetGroup = resolvePresetGroup(form, model);

        if (model == null || model.model == null)
        {
            this.displayNames(null);
            this.setList(Collections.emptyList());
            this.deselect();

            return false;
        }

        List<String> bones = new ArrayList<>(model.model.getSortedGroupKeysInHierarchyOrder());

        bones.removeIf(model.config.bones::isHidden);

        this.displayNames(model.model::getGroupDisplayName);
        this.setList(bones);

        return true;
    }

    /** Searchable picker over every bone of this list, for the panels' target buttons. */
    public void openPickMenu(String current, Consumer<String> callback)
    {
        this.openPickMenu(this.getBones(), true, current, callback);
    }

    /**
     * The same picker over an explicit set of candidates &mdash; physics narrows it down to the
     * bones a chain may end on. {@code allowNone} adds the entry that clears the target.
     */
    public void openPickMenu(List<String> candidates, boolean allowNone, String current, Consumer<String> callback)
    {
        if (candidates.isEmpty())
        {
            return;
        }

        UISearchListContextMenu<String> menu = UISearchListContextMenu.strings(UIKeys.GENERAL_PICK_BONE, allowNone, candidates, callback);

        this.getContext().replaceContextMenu(menu);
        menu.set(current == null ? "" : current);
    }

    /**
     * Per-bone presets are keyed by the model's pose group, so forms sharing a model share their
     * presets; models without a group fall back to the model id.
     */
    public static String resolvePresetGroup(ModelForm form, ModelInstance model)
    {
        String group = model != null ? model.getPoseGroup() : "";

        if (group == null || group.isEmpty())
        {
            group = form == null ? "" : form.model.get();
        }

        return group == null ? "" : group;
    }
}
