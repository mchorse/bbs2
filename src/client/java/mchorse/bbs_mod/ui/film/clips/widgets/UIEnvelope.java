package mchorse.bbs_mod.ui.film.clips.widgets;

import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.utils.FilmBindings;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.bindings.Bindings;
import mchorse.bbs_mod.ui.framework.elements.bindings.Sync;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcons;
import mchorse.bbs_mod.ui.framework.elements.context.UIInterpolationContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.TimeUtilsClient;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Envelope;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

public class UIEnvelope extends UIElement
{
    /**
     * Maps an envelope mode's slot (0 = fade in, 1 = normal, 2 = fade out, 3 = keyframes) to the
     * stored {@link Envelope#mode} value (0 = normal, 1 = fade in, 2 = fade out, 3 = keyframes),
     * and back (it's symmetric). In the {@link #mode} picker these sit at index {@code slot + 1},
     * since index 0 is the "no envelope" (disabled) option.
     */
    private static final int[] MODES = {1, 0, 2, 3};

    public UIClip<? extends Clip> panel;

    /* Reconcile key of the mode-dependent rows (-1 = not built yet) */
    private int builtIndex = -1;

    public UIIcons mode;
    public UIIcon pre;
    public UIIcon post;
    public UITrackpad fadeIn;
    public UITrackpad fadeOut;

    public UITrackpad factor;

    public UIEnvelope(UIClip<? extends Clip> panel)
    {
        super();

        this.panel = panel;

        this.mode = new UIIcons((b) ->
        {
            int index = b.getValue();

            this.panel.editor.editMultiple(this.get().enabled, (value) -> value.set(index != 0));

            if (index != 0)
            {
                this.panel.editor.editMultiple(this.get().mode, (value) -> value.set(MODES[index - 1]));
            }

            /* The render reconcile picks the change up and rebuilds the rows */
        });
        this.mode.add(Icons.CLOSE, UIKeys.CAMERA_PANELS_ENVELOPES_DISABLED);
        this.mode.add(Icons.LEFT_HANDLE, UIKeys.CAMERA_PANELS_ENVELOPES_START_D);
        this.mode.add(Icons.MAIN_HANDLE, UIKeys.CAMERA_PANELS_ENVELOPES_MODES_NORMAL);
        this.mode.add(Icons.RIGHT_HANDLE, UIKeys.CAMERA_PANELS_ENVELOPES_END_D);
        this.mode.add(Icons.CURVES, UIKeys.CAMERA_PANELS_KEYFRAMES);
        this.pre = new UIIcon(Icons.LEFT_HANDLE, (b) ->
        {
            this.getContext().replaceContextMenu(new UIInterpolationContextMenu(this.get().pre));
        });
        this.pre.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT).tooltip(UIKeys.CAMERA_PANELS_ENVELOPES_PRE);
        this.post = new UIIcon(Icons.RIGHT_HANDLE, (b) ->
        {
            this.getContext().replaceContextMenu(new UIInterpolationContextMenu(this.get().post));
        });
        this.post.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT).tooltip(UIKeys.CAMERA_PANELS_ENVELOPES_POST);

        this.fadeIn = new UITrackpad((v) ->
        {
            this.panel.editor.editMultiple(this.get().fadeIn, (value) -> value.set((float) TimeUtils.fromTime(v.floatValue())));
        });
        this.fadeIn.tooltip(UIKeys.CAMERA_PANELS_ENVELOPES_START_D);
        this.fadeOut = new UITrackpad((v) ->
        {
            this.panel.editor.editMultiple(this.get().fadeOut, (value) -> value.set((float) TimeUtils.fromTime(v.floatValue())));
        });
        this.fadeOut.tooltip(UIKeys.CAMERA_PANELS_ENVELOPES_END_D);

        /* Fades commit through editMultiple, so they carry read-through views */
        this.fadeIn.add(new Sync<>(Bindings.view(this.get().fadeIn, () -> TimeUtils.toTime(this.get().fadeIn.get().intValue())), () -> this.fadeIn.isDragging() || this.fadeIn.textbox.isFocused(), this.fadeIn::setValue));
        this.fadeOut.add(new Sync<>(Bindings.view(this.get().fadeOut, () -> TimeUtils.toTime(this.get().fadeOut.get().intValue())), () -> this.fadeOut.isDragging() || this.fadeOut.textbox.isFocused(), this.fadeOut::setValue));

        ValueDouble factor = this.get().factor;

        this.factor = new UITrackpad();
        this.factor.tooltip(UIKeys.CAMERA_PANELS_ENVELOPES_FACTOR);
        this.factor.bind(FilmBindings.value(this.panel.editor, factor));
        this.factor.context((menu) -> UIFieldBinding.actions(menu, this.panel.editor, factor));
        UIFieldBinding.insertTrackKey(this.factor, this.panel.editor, () -> factor, (p) -> UIFieldBinding.addTrack(this.panel.editor, p));

        this.column().vertical().stretch();
    }

    /**
     * The keyframes mode drives the envelope with the factor property's
     * embedded track; make sure one exists, seeded with the classic 0→1 ramp
     * the standalone envelope channel used to start with. The curve itself is
     * edited through the shared dope sheet (right-click the field → edit track).
     */
    private void ensureFactorTrack()
    {
        Envelope envelope = this.get();

        if (!envelope.factor.hasTrack())
        {
            BaseValue.edit(envelope.factor, (factor) ->
            {
                KeyframeChannel<Double> track = factor.createTrack();

                track.insert(0, 0D);
                track.insert(this.panel.clip.duration.get(), 1D);
            });
        }
    }

    private void rebuild()
    {
        int index = this.mode.getValue();
        boolean enabled = index != 0;
        int mode = enabled ? MODES[index - 1] : -1;

        this.removeAll();

        this.add(this.mode);

        if (enabled)
        {
            if (mode == 0) this.add(UI.row(0, 0, UIConstants.CONTROL_HEIGHT, this.pre, this.fadeIn), UI.row(0, 0, UIConstants.CONTROL_HEIGHT, this.post, this.fadeOut));
            else if (mode == 1) this.add(UI.row(0, 0, UIConstants.CONTROL_HEIGHT, this.pre, this.fadeIn));
            else if (mode == 2) this.add(UI.row(0, 0, UIConstants.CONTROL_HEIGHT, this.post, this.fadeOut));
            else
            {
                this.ensureFactorTrack();
                this.add(this.factor);
            }
        }

        if (this.hasParent())
        {
            this.panel.panels.resize();

            if (mode == 3)
            {
                this.initiate();
            }
        }
    }

    public void initiate()
    {
        TimeUtilsClient.configure(this.fadeIn, 0);
        TimeUtilsClient.configure(this.fadeOut, 0);
    }

    public Envelope get()
    {
        return this.panel.clip.envelope;
    }

    /**
     * Reconcile the mode picker and the mode-dependent rows against the envelope
     * values before the children render (mutating the tree mid-iteration isn't
     * safe, so this can't live in a display view). Covers the mode callback's own
     * edits, undo/redo and multi-clip edits alike.
     */
    @Override
    public void render(UIContext context)
    {
        Envelope envelope = this.get();
        int index = envelope.enabled.get() ? MODES[envelope.mode.get()] + 1 : 0;

        if (index != this.builtIndex)
        {
            this.builtIndex = index;
            this.mode.setValue(index);
            this.rebuild();
        }

        super.render(context);
    }
}
