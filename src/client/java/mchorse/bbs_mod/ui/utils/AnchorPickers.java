package mchorse.bbs_mod.ui.utils;

import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Shared context-menu pickers for choosing a scene actor (replay) and one of its
 * form attachment bones. Used by the film's tracker/orbit/look clips, the replay
 * properties and the anchor form panel — anywhere a value points at "actor N,
 * attachment X". Extracted from the former anchor keyframe value panel.
 */
public class AnchorPickers
{
    public static void displayActors(UIContext context, IntObjectMap<IEntity> entities, int value, Consumer<Integer> callback)
    {
        List<UIFilmPanel> children = context.menu.main.getChildren(UIFilmPanel.class);
        UIFilmPanel panel = children.isEmpty() ? null : children.get(0);
        List<Replay> replays = panel != null ? panel.getData().replays.getList() : null;

        List<Label<Integer>> labels = new ArrayList<>();

        labels.add(new Label<>(UIKeys.GENERAL_NONE, -1));

        for (int i = 0; i < entities.size(); i++)
        {
            IEntity entity = entities.get(i);

            if (entity == null)
            {
                continue;
            }

            Replay replay = replays == null ? null : replays.get(i);
            Form form = entity.getForm();
            String stringLabel = i + (replay != null ? " - " + replay.getName() : (form == null ? "" : " - " + form.getFormIdOrName()));

            labels.add(new Label<>(IKey.constant(stringLabel), i));
        }

        UISearchListContextMenu<Integer> menu = new UISearchListContextMenu<>(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ACTOR, labels, (label) -> callback.accept(label.value));

        context.replaceContextMenu(menu);
        menu.set(value);
    }

    public static void displayAttachments(UIFilmPanel panel, int index, String value, Consumer<String> consumer)
    {
        IEntity entity = panel.getController().getEntities().get(index);

        if (entity == null || entity.getForm() == null)
        {
            return;
        }

        Form form = entity.getForm();
        List<String> attachments = new ArrayList<>(FormUtilsClient.getRenderer(form).collectMatrices(entity, 0F).keySet());

        if (attachments.isEmpty())
        {
            return;
        }

        List<Label<String>> labels = new ArrayList<>();

        for (String attachment : attachments)
        {
            labels.add(new Label<>(IKey.constant(attachment), attachment));
        }

        UISearchListContextMenu<String> menu = new UISearchListContextMenu<>(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, labels, (label) -> consumer.accept(label.value));

        panel.getContext().replaceContextMenu(menu);
        menu.set(value);
    }
}
