package mchorse.bbs_mod.ui.forms.editors;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.GizmoDrag;

/**
 * The viewport-side contract a {@link UIForm} (and its category panels) needs from
 * whatever hosts it. The form editor panels don't care where the form is rendered —
 * they only need the entity the form is posed on (for collecting bone matrices), a
 * gizmo drag built against the host's viewport (for G/S/R hotkey drags), and the tick
 * the preview is currently posed at (for sampling-based world-transform helpers).
 *
 * Implementations: the standalone {@link UIFormEditor} (its own preview renderer) and
 * the film editor's inline form host (the film preview viewport).
 */
public interface IFormEditorHost
{
    /**
     * The entity the edited form is rendered/posed on; used with
     * {@code FormRenderer.collectMatrices(entity, transition)} to resolve bone origins.
     */
    IEntity getTargetEntity();

    /**
     * Build a {@link GizmoDrag} for hotkey-dragging the given transform against this
     * host's viewport (camera + area + current transition).
     */
    GizmoDrag buildHotkeyDrag(UIPropTransform transform);

    /**
     * Tick at which the previewed form is currently posed. Sampling-based helpers
     * (world transform paste, rotate-axes extraction) must sample at this tick to see
     * the same pose the viewport shows.
     */
    float getSamplingTick();

    /**
     * Field binding for animatable form properties, or null when this host has no
     * timeline (the standalone editor) — panels fall back to plain static writes then.
     */
    default IFormFieldBinding getFieldBinding()
    {
        return null;
    }
}
