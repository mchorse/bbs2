package mchorse.bbs_mod.ui.framework.elements.input.keyframes;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public class UIAddKeyframeUtils
{
    public static <T> void openMenu(UIContext context, String cacheKey, Collection<T> candidates, Function<T, String> label, Consumer<T> callback)
    {
        if (candidates.isEmpty())
        {
            return;
        }

        List<Label<T>> labels = new ArrayList<>();

        for (T candidate : candidates)
        {
            labels.add(new Label<>(IKey.constant(label.apply(candidate)), candidate));
        }

        context.replaceContextMenu(new UISearchListContextMenu<>(UIKeys.FILM_ADD_KEYFRAME, labels, (picked) -> callback.accept(picked.value)).rememberAs(cacheKey));
    }

    public static Keyframe insertAndReveal(UIKeyframeEditor editor, String sheetId, float tick)
    {
        if (editor == null)
        {
            return null;
        }

        IUIKeyframeGraph graph = editor.view.getGraph();
        UIKeyframeSheet sheet = graph.getSheet(sheetId);

        if (sheet == null)
        {
            return null;
        }

        Keyframe keyframe = AutoKey.findKeyframe(sheet.channel, tick);

        if (keyframe == null)
        {
            keyframe = graph.addKeyframe(sheet, tick, null);
        }
        else
        {
            graph.clearSelection();
            sheet.selection.add(keyframe);
            graph.pickKeyframe(keyframe);
        }

        editor.view.getDopeSheet().reveal(sheet);

        return keyframe;
    }
}
