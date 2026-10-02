package mchorse.bbs_mod.ui.film.replays;

import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.AnchorRebase;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.utils.AutoKey;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.AnchorPickers;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIReplayAnchorPanel extends UIElement
{
    private final UIFilmPanel filmPanel;

    public UIElement properties;
    public UIButton actor;
    public UIButton attachment;
    public UIButton detach;
    public UIToggle keepTransform;
    public UIToggle translate;
    public UIToggle scale;
    public UIPropTransform transform;

    private Replay replay;
    private Anchor editAnchor;

    public UIReplayAnchorPanel(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        this.actor = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ACTOR, (b) -> this.displayActors());
        this.decorate(this.actor);
        this.attachment = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, (b) -> this.displayAttachments());
        this.decorate(this.attachment);
        this.detach = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_DETACH, (b) -> this.detach());
        this.detach.tooltip(UIKeys.GENERIC_KEYFRAMES_ANCHOR_DETACH_TOOLTIP);

        this.keepTransform = new UIToggle(UIKeys.GENERIC_KEYFRAMES_ANCHOR_KEEP_TRANSFORM, BBSSettings.anchorKeepTransform.get(), (b) -> BBSSettings.anchorKeepTransform.set(b.getValue()));
        this.keepTransform.tooltip(UIKeys.GENERIC_KEYFRAMES_ANCHOR_KEEP_TRANSFORM_TOOLTIP);

        this.translate = new UIToggle(UIKeys.TRANSFORMS_TRANSLATE, (b) -> this.retarget((anchor) -> anchor.translate = b.getValue()));
        this.decorate(this.translate);
        this.scale = new UIToggle(UIKeys.TRANSFORMS_SCALE, (b) -> this.retarget((anchor) -> anchor.scale = b.getValue()));
        this.decorate(this.scale);

        this.transform = new UIPropTransform();
        this.transform.enableHotkeys(() -> this.filmPanel.getController().isAnchorGizmo());
        this.decorate(this.transform);
        this.transform.callbacks(() ->
        {
            this.retargetTransform();

            if (this.replay != null)
            {
                this.replay.anchor.preNotify();
            }
        }, this::commitTransform);
        this.transform.editStart(this::retargetTransform);
        this.transform.editEnd(this::finishGizmo);
        this.transform.hotkeyDrag(() -> this.buildGizmoDrag(this.getTransition()));

        UISection target = new UISection(UIKeys.GENERIC_KEYFRAMES_ANCHOR_TITLE);

        target.fields.add(this.actor, this.attachment, this.detach, this.keepTransform, this.translate, this.scale);
        target.rememberAs("form_anchor_target");

        UISection transform = new UISection(UIKeys.FORMS_EDITORS_GENERAL_SECTION_TRANSFORM);

        transform.fields.add(this.transform);
        transform.rememberAs("form_anchor_transform");

        this.properties = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.properties.full(this);
        this.properties.add(target, transform);
        this.add(this.properties);
    }

    public void setReplay(Replay replay)
    {
        if (this.replay == replay)
        {
            return;
        }

        if (this.transform.isEditing())
        {
            this.transform.acceptChanges();
        }

        if (this.replay != null)
        {
            this.replay.anchor.setRuntimeValue(null);
        }

        this.replay = replay;
        this.editAnchor = null;
        this.transform.setTransform(replay == null ? null : this.currentAnchor().transform);
    }

    private void decorate(UIElement field)
    {
        UIFieldBinding.replayDecorate(field, this.filmPanel, () -> this.replay == null ? null : this.replay.anchor);
        field.accent(() -> UIFieldBinding.accentAt(this.filmPanel, this.replay == null ? null : this.replay.anchor));
    }

    private Anchor editTarget()
    {
        ValueAnchor property = this.replay.anchor;

        if (!property.isAnimated() && !this.filmPanel.isAutoKey())
        {
            return property.getOriginalValue();
        }

        boolean created = !property.hasTrack();
        KeyframeChannel<Anchor> channel = property.createTrack();
        int tick = this.filmPanel.getCursor();
        Keyframe<Anchor> keyframe = AutoKey.findKeyframe(channel, tick);
        boolean inserted = keyframe == null;

        if (inserted)
        {
            Anchor sample = this.currentAnchor();

            BaseValue.edit(channel, (c) -> AutoKey.ensureKeyframe(c, tick).setValue(sample));
            keyframe = AutoKey.findKeyframe(channel, tick);
        }

        if (created)
        {
            this.filmPanel.getEditorState().markTracksChanged();
        }

        this.filmPanel.replayEditor.addEditedKeyframeToSelection(channel, keyframe, inserted);

        return keyframe.getValue();
    }

    private void editValue(Consumer<Anchor> change)
    {
        Anchor target = this.editTarget();

        BaseValue.edit(this.replay.anchor, (property) -> change.accept(target));
    }

    private void retargetTransform()
    {
        if (this.replay == null)
        {
            return;
        }

        this.editAnchor = this.editTarget();

        if (this.transform.getTransform() != this.editAnchor.transform)
        {
            this.transform.setTransform(this.editAnchor.transform);
        }
    }

    private void commitTransform()
    {
        if (this.replay == null)
        {
            return;
        }

        Transform live = this.transform.getTransform();

        if (live == null)
        {
            this.replay.anchor.postNotify();

            return;
        }

        this.editValue((anchor) ->
        {
            if (anchor.transform != live)
            {
                anchor.transform.copy(live);
            }
        });

        this.transform.setTransform(live);
    }

    private void finishGizmo()
    {
        this.commitTransform();

        if (this.replay != null)
        {
            this.replay.anchor.setRuntimeValue(null);
        }

        this.editAnchor = null;
    }

    public void holdEditedGizmoPose()
    {
        if (this.replay != null && this.replay == this.filmPanel.getEditorState().getReplay() && this.transform.isEditing() && this.editAnchor != null)
        {
            this.replay.anchor.setRuntimeValue(this.editAnchor);
        }
    }

    public GizmoDrag buildGizmoDrag(float transition)
    {
        Camera camera = this.filmPanel.getCamera();
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, this.filmPanel.preview.getViewport());
        IEntity entity = this.filmPanel.getController().getCurrentEntity();

        if (drag == null || this.replay == null || entity == null)
        {
            return drag;
        }

        this.retargetTransform();

        Replay replay = this.replay;
        Anchor live = this.editAnchor;
        Supplier<Matrix4f> matrixSampler = () ->
        {
            replay.anchor.setRuntimeValue(live);

            Matrix4f matrix = BaseFilmController.getGizmoAnchorCompositeMatrix(this.filmPanel.getController().getEntities(), entity, replay, camera.position.x, camera.position.y, camera.position.z, transition);

            return matrix == null ? new Matrix4f() : matrix;
        };

        drag.setRotateAxes(GizmoDrag.computeRotateAxes(this.transform.getTransform(), matrixSampler));
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(this.transform.getTransform(), () -> matrixSampler.get().getTranslation(new Vector3f())));
        replay.anchor.setRuntimeValue(live);

        return drag;
    }

    private float getTransition()
    {
        UIContext context = this.filmPanel.getContext();

        return this.filmPanel.isRunning() && context != null ? context.getTransition() : 0F;
    }

    private void displayActors()
    {
        if (this.replay != null)
        {
            AnchorPickers.displayActors(this.getContext(), this.filmPanel.getController().getEntities(), this.currentAnchor().replay, (actor) -> this.retarget((anchor) -> anchor.replay = actor));
        }
    }

    private void displayAttachments()
    {
        if (this.replay != null)
        {
            Anchor anchor = this.currentAnchor();

            AnchorPickers.displayAttachments(this.filmPanel, anchor.replay, anchor.attachment, (attachment) -> this.retarget((value) -> value.attachment = attachment));
        }
    }

    private void retarget(Consumer<Anchor> change)
    {
        if (this.replay == null)
        {
            return;
        }

        Anchor from = this.currentAnchor();
        Anchor to = from.copy();

        change.accept(to);

        boolean rebased = BBSSettings.anchorKeepTransform.get() && !from.hasSameTarget(to) && this.rebase(from, to);

        this.editValue((anchor) ->
        {
            change.accept(anchor);

            if (rebased)
            {
                anchor.transform.copy(to.transform);
            }
        });

        if (rebased)
        {
            this.transform.setTransform(this.currentAnchor().transform);
        }
    }

    private void detach()
    {
        if (this.replay == null)
        {
            return;
        }

        if (this.transform.isEditing())
        {
            this.transform.acceptChanges();
        }

        IntObjectMap<IEntity> entities = this.filmPanel.getController().getEntities();
        IEntity entity = entities.get(this.filmPanel.getData().replays.getList().indexOf(this.replay));
        int tick = this.filmPanel.getCursor();
        float transition = this.getTransition();
        Anchor from = this.replay.anchor.evaluateAt(this.replay.getTick(tick + transition));
        Vector3d position = new Vector3d();
        Anchor anchor = AnchorRebase.detach(entities, entity, this.replay, transition, from, position);

        if (anchor == null)
        {
            return;
        }

        Point relative = Film.getRelativeCoordinates(this.replay);

        BaseValue.edit(this.replay, IValueListener.FLAG_UNMERGEABLE, (replay) ->
        {
            this.insertKeyframe(replay.props.x, tick, position.x - relative.x);
            this.insertKeyframe(replay.props.y, tick, position.y - relative.y);
            this.insertKeyframe(replay.props.z, tick, position.z - relative.z);
            this.insertKeyframe(replay.anchor, tick, anchor);
        });

        this.replay.anchor.setRuntimeValue(null);
        this.editAnchor = null;
        this.transform.setTransform(anchor.transform);
        this.filmPanel.getEditorState().markTracksChanged();
    }

    private <T> void insertKeyframe(BaseKeyframeFactoryValue<T> property, int tick, T value)
    {
        KeyframeChannel<T> channel = property.createTrack();
        boolean inserted = AutoKey.findKeyframe(channel, tick) == null;
        Keyframe<T> keyframe = AutoKey.ensureKeyframe(channel, tick);

        keyframe.setValue(value);
        this.filmPanel.replayEditor.addEditedKeyframeToSelection(channel, keyframe, inserted);
    }

    private boolean rebase(Anchor from, Anchor to)
    {
        IntObjectMap<IEntity> entities = this.filmPanel.getController().getEntities();
        IEntity entity = entities.get(this.filmPanel.getData().replays.getList().indexOf(this.replay));

        return AnchorRebase.keepWorldTransform(entities, entity, this.replay, 0F, from, to);
    }

    private Anchor currentAnchor()
    {
        ValueAnchor property = this.replay.anchor;
        int tick = this.filmPanel.getCursor();

        if (property.isAnimated())
        {
            Keyframe<Anchor> keyframe = AutoKey.findKeyframe(property.getTrack(), tick);

            if (keyframe != null)
            {
                return keyframe.getValue().copy();
            }
        }

        Anchor value = property.evaluateAt(tick);

        if (value.previous == null || value.x >= 1F)
        {
            return value.copy();
        }

        if (value.x <= 0F)
        {
            return value.previous.copy();
        }

        Anchor sample = value.copy();

        sample.transform.copy(value.previous.transform);
        sample.transform.lerp(value.transform, value.x);

        return sample;
    }

    @Override
    public void render(UIContext context)
    {
        this.detach.setEnabled(this.replay != null && !this.replay.relative.get());

        if (this.replay != null)
        {
            Anchor anchor = this.currentAnchor();

            this.translate.setValue(anchor.translate);
            this.scale.setValue(anchor.scale);

            if (!this.transform.isEditing() && !this.transform.isInteracting())
            {
                this.transform.setTransform(anchor.transform);
            }
        }

        super.render(context);
    }
}
