package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;

/**
 * A single help article: an icon, a title, an abridged description shown in the
 * help card, and a link to the full guide (e.g. a YouTube video).
 */
public class UIHelpEntry
{
    public final String key;
    public final Icon icon;
    public final IKey title;
    public final IKey description;
    public final String url;

    public UIHelpEntry(String key, Icon icon, IKey title, IKey description, String url)
    {
        this.key = key;
        this.icon = icon;
        this.title = title;
        this.description = description;
        this.url = url;
    }

    public boolean hasUrl()
    {
        return this.url != null && !this.url.isEmpty();
    }
}
