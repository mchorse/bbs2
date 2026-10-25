package mchorse.bbs_mod.ui.forms.editors;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import org.joml.Matrix4f;

import java.util.function.Supplier;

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
     * Live sampler of the absolute matrix (rotation and scale included) of the bone at
     * {@code path} while {@code live} holds its in-progress edit value, or null when this
     * host can't sample bones. All samples of one sampler share one camera and transition.
     */
    default Supplier<Matrix4f> getBoneSampler(String path, BaseKeyframeFactoryValue<?> property, Object live)
    {
        return null;
    }

    default IFormFieldBinding getFieldBinding()
    {
        return null;
    }
}
