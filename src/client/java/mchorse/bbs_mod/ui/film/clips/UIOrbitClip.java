package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.modifiers.OrbitClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.clips.widgets.UIValueGroup;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.AnchorPickers;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Vector3f;

import java.util.List;

public class UIOrbitClip extends UIClip<OrbitClip>
{
    public UIButton selector;
    public UIToggle copy;
    public UITrackpad yaw;
    public UITrackpad pitch;
    public UIValueGroup offset;
    public UITrackpad distance;

    public UIOrbitClip(OrbitClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.selector = new UIButton(UIKeys.CAMERA_PANELS_TARGET_TITLE, (b) ->
        {
            UIFilmPanel panel = this.getParent(UIFilmPanel.class);

            if (panel != null)
            {
                AnchorPickers.displayActors(this.getContext(), panel.getController().getEntities(), this.clip.selector.get(), (i) -> this.clip.selector.set(i));
            }
        });
        this.selector.tooltip(UIKeys.CAMERA_PANELS_TARGET_TOOLTIP);

        this.copy = this.view(new UIToggle(UIKeys.CAMERA_PANELS_COPY_ENTITY, false, (b) -> this.clip.copy.set(b.getValue())), this.clip.copy);
        this.copy.tooltip(UIKeys.CAMERA_PANELS_COPY_ENTITY_TOOLTIP);

        this.yaw = this.bind(new UITrackpad(), this.clip.yaw);
        this.yaw.tooltip(UIKeys.CAMERA_PANELS_YAW);

        this.pitch = this.bind(new UITrackpad(), this.clip.pitch);
        this.pitch.tooltip(UIKeys.CAMERA_PANELS_PITCH);

        this.offset = new UIValueGroup(UIKeys.CAMERA_PANELS_OFFSET, this.editor,
            new ValueDouble[] {this.clip.x, this.clip.y, this.clip.z},
            new IKey[] {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z});

        this.distance = this.bind(new UITrackpad(), this.clip.distance);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_TARGET, this.selector, this.copy));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_DISTANCE, this.distance));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_ANGLE, UI.row(5, 0, 20, this.yaw, this.pitch)));
        this.panels.add(this.offset);
    }

    @Override
    public void editClip(Position position)
    {
        super.editClip(position);

        List<IEntity> entities = this.clip.getEntities(this.editor.getClipContext());

        if (entities.isEmpty())
        {
            return;
        }

        float yaw = position.angle.yaw;
        float pitch = position.angle.pitch;
        float distance = this.clip.distance.get();

        IEntity entity = entities.get(0);
        Vector3f direction = new Vector3f(Matrices.rotation(MathUtils.toRad(pitch), MathUtils.toRad(-yaw)));

        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();

        /* The entity is in world space while the pipeline position is in film space */
        Point filmRelative = Film.getRelativeCoordinates(this.editor.getClipContext().clips);

        x -= filmRelative.x;
        y -= filmRelative.y;
        z -= filmRelative.z;

        double oX = position.point.x - x;
        double oY = position.point.y - y;
        double oZ = position.point.z - z;

        Angle angle = Angle.angle(-direction.x, -direction.y, -direction.z);

        direction.set(Matrices.rotation(MathUtils.toRad(angle.pitch), MathUtils.toRad(-angle.yaw)));

        UIFieldBinding.set(this.editor, this.clip.x, oX - direction.x * distance);
        UIFieldBinding.set(this.editor, this.clip.y, oY - direction.y * distance);
        UIFieldBinding.set(this.editor, this.clip.z, oZ - direction.z * distance);

        if (this.clip.copy.get())
        {
            float entityYaw = entity.getHeadYaw();
            float entityPitch = -entity.getPitch();

            direction.rotateY(MathUtils.toRad(entityYaw));
            direction.rotateX(MathUtils.toRad(entityPitch));

            angle = Angle.angle(-direction.x, -direction.y, -direction.z);
            angle.pitch = -angle.pitch;
        }

        UIFieldBinding.set(this.editor, this.clip.yaw, angle.yaw);
        UIFieldBinding.set(this.editor, this.clip.pitch, angle.pitch);
    }
}
