package mchorse.bbs_mod.ui.help;

import mchorse.bbs_mod.l10n.keys.IKey;

/**
 * A single help article: a title, an abridged description shown in the help
 * card, and a link to the full guide (e.g. a YouTube video).
 */
public class UIHelpEntry
{
    public final String key;
    public final IKey title;
    public final IKey description;
    public final String url;

    public UIHelpEntry(String key, IKey title, IKey description, String url)
    {
        this.key = key;
        this.title = title;
        this.description = description;
        this.url = url;
    }

    public boolean hasUrl()
    {
        return this.url != null && !this.url.isEmpty();
    }
}
