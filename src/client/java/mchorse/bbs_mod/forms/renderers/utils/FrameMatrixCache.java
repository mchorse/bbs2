package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.FormRenderer;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Per-render-pass memo for {@link FormRenderer#collectMatrices(IEntity, float)}.
 *
 * <p>That call is not cheap: it resets the pose and re-solves IK from scratch every
 * time (see {@code ModelFormRenderer#collectMatrices}). The film viewport asks for the
 * same entity's matrices several times in one pass — the anchor chain is resolved twice
 * (camera-relative and world), the bone/preview gizmos each resolve it, and several
 * children can be anchored to the same parent. This collapses all of those to a single
 * solve per (entity, transition).</p>
 *
 * <p>The memo is only valid while the pose is frozen — i.e. AFTER {@code startRenderFrame}
 * has applied this frame's animation, and NOT during {@code startRenderFrame} itself (the
 * pose is mid-mutation there) or gizmo-drag sampling (which deliberately perturbs the
 * transform between calls). It is therefore scoped explicitly around the render loops via
 * {@link #begin()}/{@link #end()}; outside a scope every lookup computes live, so a missing
 * scope only forfeits the speed-up, never correctness. Keyed by (entity, transition): the
 * onion skin re-poses an entity to ghost ticks mid-pass but neither collects a re-posed
 * entity's matrices (its ghosts draw no gizmo) nor leaves it re-posed (it restores the
 * playhead pose), so a cached entry only ever holds the entity's current-frame pose.</p>
 */
public final class FrameMatrixCache
{
    private static int depth;
    private static final Map<IEntity, Entry> ENTRIES = new IdentityHashMap<>();

    private FrameMatrixCache()
    {}

    /** Open a caching scope. Nestable (nested film rendering); the memo clears at the outermost close. */
    public static void begin()
    {
        depth += 1;
    }

    public static void end()
    {
        depth -= 1;

        if (depth <= 0)
        {
            depth = 0;
            ENTRIES.clear();
        }
    }

    /**
     * The entity's matrix cache, reusing this pass's earlier result when the pose is
     * frozen (an active scope). Outside a scope it always computes live.
     */
    public static MatrixCache collect(FormRenderer renderer, IEntity entity, float transition)
    {
        if (depth <= 0 || entity == null)
        {
            return renderer.collectMatrices(entity, transition);
        }

        Entry entry = ENTRIES.get(entity);

        if (entry != null && entry.transition == transition)
        {
            return entry.cache;
        }

        MatrixCache cache = renderer.collectMatrices(entity, transition);

        if (entry == null)
        {
            entry = new Entry();
            ENTRIES.put(entity, entry);
        }

        entry.transition = transition;
        entry.cache = cache;

        return cache;
    }

    private static final class Entry
    {
        private float transition;
        private MatrixCache cache;
    }
}
