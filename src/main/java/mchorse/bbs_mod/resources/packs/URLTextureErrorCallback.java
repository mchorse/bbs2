package mchorse.bbs_mod.resources.packs;

import mchorse.bbs_mod.events.Callback;

public interface URLTextureErrorCallback
{
    public static final Callback<URLTextureErrorCallback> EVENT = new Callback<>( (listeners) -> (url, error) ->
        {
            for (URLTextureErrorCallback listener : listeners)
            {
                listener.onError(url, error);
            }
        }
    );

    public void onError(String url, URLError error);
}