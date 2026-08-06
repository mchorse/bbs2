package mchorse.bbs_mod.ui.forms.editors;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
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
    default IFormFieldBinding getFieldBinding()
    {
        return null;
    }
}
