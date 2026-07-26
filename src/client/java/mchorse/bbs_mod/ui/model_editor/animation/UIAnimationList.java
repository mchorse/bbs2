package mchorse.bbs_mod.ui.model_editor.animation;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Animation mode's animation list: a {@link UIStringList} over the model's
 * animations plus their management operations (add, rename, duplicate, remove
 * — all in the list's context menu). It owns the current animation selection.
 *
 * <p>The list is created here and handed to the editor (which places it in its
 * sidebar); the editor asks this for the selected animation and is notified, via
 * {@link UIModelAnimationEditor#animationSelected()}, whenever the selection
 * changes so it can reset playback and rebuild the dope sheet. Structural edits
 * mark the document dirty through the editor's shared
 * {@code panel.animationChanged()} chokepoint.</p>
 */
public class UIAnimationList
{
    private final UIModelAnimationEditor editor;
    private final UIStringList animations;

    public UIAnimationList(UIModelAnimationEditor editor)
    {
        this.editor = editor;

        this.animations = new UIStringList((list) -> this.editor.animationSelected());
        this.animations.background().h(UIStringList.DEFAULT_HEIGHT * 8);
        this.animations.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.MODEL_EDITOR_ANIMATION_ADD, () -> this.addAnimation());

            Animation animation = this.getSelectedAnimation();

            if (animation != null)
            {
                menu.action(Icons.EDIT, UIKeys.MODEL_EDITOR_ANIMATION_RENAME, () -> this.renameAnimation(animation));
                menu.action(Icons.DUPE, UIKeys.MODEL_EDITOR_ANIMATION_DUPE, () -> this.dupeAnimation(animation));
                menu.action(Icons.REMOVE, UIKeys.MODEL_EDITOR_ANIMATION_REMOVE, () -> this.removeAnimation(animation));
            }
        });
        this.animations.expand();
    }

    public UIStringList getList()
    {
        return this.animations;
    }

    private Animations animations()
    {
        return this.editor.data.getModelInstance().getAnimations();
    }

    public Animation getSelectedAnimation()
    {
        if (this.editor.data == null)
        {
            return null;
        }

        String current = this.animations.getCurrentFirst();

        return current == null ? null : this.animations().get(current);
    }

    /* Filling */

    /**
     * Rebuild the list from the model's animations, restoring the previous
     * selection or defaulting it, then notify the editor so the rest of the tab
     * follows the new selection.
     */
    public void fill()
    {
        String selected = this.animations.getCurrentFirst();

        this.animations.clear();

        if (this.editor.data != null)
        {
            List<String> names = new ArrayList<>();

            for (Animation animation : this.animations().getAll())
            {
                names.add(animation.id);
            }

            names.sort(String.CASE_INSENSITIVE_ORDER);
            this.animations.add(names);

            if (selected != null && names.contains(selected))
            {
                this.animations.setCurrent(selected);
            }
            else if (!names.isEmpty())
            {
                /* default the selection to "idle" (the conventional resting
                 * animation), else the first one, so entering the tab lands
                 * on something editable */
                this.animations.setCurrent(this.defaultAnimation(names));
            }
        }

        this.editor.animationSelected();
    }

    /**
     * The animation to select when none was previously chosen: the one named
     * "idle" (case-insensitive), otherwise the first in the list.
     */
    private String defaultAnimation(List<String> names)
    {
        for (String name : names)
        {
            if (name.equalsIgnoreCase("idle"))
            {
                return name;
            }
        }

        return names.get(0);
    }

    /* Animation management */

    private void addAnimation()
    {
        this.prompt(UIKeys.MODEL_EDITOR_ANIMATION_ADD, (name) ->
        {
            Animation animation = new Animation(name, BBSModClient.getModels().parser);

            animation.setLength(1D);
            this.animations().add(animation);
            this.editor.panel.animationChanged();
            this.fill();
            this.animations.setCurrentScroll(name);
            this.editor.animationSelected();
        });
    }

    private void renameAnimation(Animation animation)
    {
        this.prompt(UIKeys.MODEL_EDITOR_ANIMATION_RENAME, (name) ->
        {
            /* animation ids are final, so renaming re-wraps the same parts */
            Animation renamed = new Animation(name, animation.parser);

            renamed.parts = animation.parts;
            renamed.setLength(animation.getLength());

            this.animations().animations.remove(animation.id);
            this.animations().add(renamed);
            this.editor.panel.animationChanged();
            this.fill();
            this.animations.setCurrentScroll(name);
            this.editor.animationSelected();
        });
    }

    private void dupeAnimation(Animation animation)
    {
        this.prompt(UIKeys.MODEL_EDITOR_ANIMATION_DUPE, (name) ->
        {
            /* serialization round trip = deep copy */
            Animation copy = new Animation(name, animation.parser);

            copy.fromData(animation.toData());
            this.animations().add(copy);
            this.editor.panel.animationChanged();
            this.fill();
            this.animations.setCurrentScroll(name);
            this.editor.animationSelected();
        });
    }

    private void removeAnimation(Animation animation)
    {
        this.animations().animations.remove(animation.id);
        this.editor.panel.animationChanged();
        this.fill();
    }

    /**
     * Ask for a NEW animation name; empty, whitespace-only and taken names
     * are silently rejected.
     */
    private void prompt(IKey title, Consumer<String> callback)
    {
        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(title, UIKeys.MODEL_EDITOR_MODEL_NAME_PROMPT, (name) ->
        {
            String trimmed = name.trim();

            if (this.editor.data != null && !trimmed.isEmpty() && this.animations().get(trimmed) == null)
            {
                callback.accept(trimmed);
            }
        });

        UIOverlay.addOverlay(this.editor.getContext(), panel);
    }
}
