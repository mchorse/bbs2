package mchorse.bbs_mod.events;

import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.events.Callback;

public interface ModelBlockEntityUpdateCallback
{
    public static final Callback<ModelBlockEntityUpdateCallback> EVENT = new Callback<>( (listeners) ->
    {
        return (entity) ->
        {
            for (ModelBlockEntityUpdateCallback listener : listeners)
            {
                listener.update(entity);
            }
        };
    });

    public void update(ModelBlockEntity entity);
}