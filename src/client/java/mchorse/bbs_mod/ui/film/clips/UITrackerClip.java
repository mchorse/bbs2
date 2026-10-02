package mchorse.bbs_mod.ui.film.clips;

import io.netty.util.collection.IntObjectMap;
import mchorse.bbs_mod.camera.clips.modifiers.TrackerClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.clips.widgets.UIValueGroup;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.utils.AnchorPickers;
import mchorse.bbs_mod.utils.MatrixUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Matrix3d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

public class UITrackerClip extends UIClip<TrackerClip>
{
    public UIButton selector;
    public UIButton group;

    public UIValueGroup position;
    public UIValueGroup angle;

    public UIToggle lookAt;
    public UIToggleIcons active;

    public UITrackerClip(TrackerClip clip, IUIClipsDelegate editor)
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
        this.group = new UIButton(UIKeys.GENERIC_KEYFRAMES_ANCHOR_PICK_ATTACHMENT, (b) ->
        {
            AnchorPickers.displayAttachments(this.getParent(UIFilmPanel.class), this.clip.selector.get(), this.clip.group.get(), (attachment) -> this.clip.group.set(attachment));
        });

        this.position = new UIValueGroup(UIKeys.CAMERA_PANELS_OFFSET, this.editor,
            new ValueDouble[] {this.clip.x, this.clip.y, this.clip.z},
            new IKey[] {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z});
        this.angle = new UIValueGroup(UIKeys.CAMERA_PANELS_ANGLE, this.editor,
            new ValueDouble[] {this.clip.yaw, this.clip.pitch, this.clip.roll, this.clip.fov},
            new IKey[] {UIKeys.CAMERA_PANELS_YAW, UIKeys.CAMERA_PANELS_PITCH, UIKeys.CAMERA_PANELS_ROLL, UIKeys.CAMERA_PANELS_FOV});

        this.lookAt = this.view(new UIToggle(UIKeys.CAMERA_PANELS_LOOK_AT, b -> this.clip.lookAt.set(b.getValue())), this.clip.lookAt);
        this.active = this.view(UICameraUtils.createActiveMask((icons) -> this.clip.active.set(icons.getValue())), this.clip.active);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_TARGET, this.selector, this.group));
        this.panels.add(this.position);
        this.panels.add(this.angle);
        this.panels.add(this.lookAt);
        this.panels.add(this.active);
    }

    @Override
    public void editClip(Position position)
    {
        if (this.clip.lookAt.get())
        {
            return;
        }

        UIFilmPanel panel = this.getParent(UIFilmPanel.class);

        if (panel != null)
        {
            IntObjectMap<IEntity> entities = panel.getController().getEntities();
            int index = this.clip.selector.get();
            IEntity entity = index >= 0 && entities.containsKey(index) ? entities.get(index) : null;
            Form form = entity == null ? null : entity.getForm();
            String targetGroup = this.clip.group.get();

            if (form != null)
            {
                MatrixCache map = FormUtilsClient.getRenderer(form).collectMatrices(entity, 0F);

                if (map.has(targetGroup))
                {
                    this.invertPosition(position, entity, entities, form, map, targetGroup);
                }
            }
        }

        UIFieldBinding.set(this.editor, this.clip.fov, (double) position.angle.fov);

        super.editClip(position);
    }

    private void invertPosition(Position position, IEntity entity, IntObjectMap<IEntity> entities, Form form, MatrixCache map, String targetGroup)
    {
        Film film = this.editor.getFilm();
        Point filmRelative = film == null ? Point.ZERO : film.relativeCoordinates.get();
        double refX = filmRelative.x;
        double refY = filmRelative.y;
        double refZ = filmRelative.z;

        Matrix4f formTransform = BaseFilmController.getMatrixForRenderWithRotation(entity, refX, refY, refZ, 0F);
        Pair<Matrix4f, Float> totalMatrix = BaseFilmController.getTotalMatrix(entities, BaseFilmController.getAnchor(entity), formTransform, refX, refY, refZ, 0F, 0);

        if (totalMatrix.a != null)
        {
            formTransform = totalMatrix.a;
        }

        formTransform.mul(map.get(targetGroup).matrix());

        Vector3f bone = formTransform.getTranslation(new Vector3f());
        Matrix3d trackerRot = new Matrix3d(formTransform);

        if (Math.abs(trackerRot.determinant()) > 1.0E-8)
        {
            /* Position */
            Matrix3d inverseRot = new Matrix3d(trackerRot).invert();

            Vector3d localOffset = new Vector3d(
                position.point.x - bone.x,
                position.point.y - bone.y,
                position.point.z - bone.z
            );

            inverseRot.transform(localOffset);

            UIFieldBinding.set(this.editor, this.clip.x, localOffset.x);
            UIFieldBinding.set(this.editor, this.clip.y, localOffset.y);
            UIFieldBinding.set(this.editor, this.clip.z, localOffset.z);

            /* Rotation */
            double pitchRad = Math.toRadians(position.angle.pitch);
            double yawRad = -Math.toRadians(position.angle.yaw + 180F);
            double rollRad = Math.toRadians(position.angle.roll);
            Matrix3d finalRot = MatrixUtils.RotationOrder.YXZ.getRotationMatrixFromXYZ(pitchRad, yawRad, rollRad);

            Matrix3d offsetRot = new Matrix3d(inverseRot).mul(finalRot);
            Vector3d offsetEuler = MatrixUtils.RotationOrder.YXZ.getEulerAngles(offsetRot);
            Vector3f euler = new Vector3f((float) offsetEuler.x, (float) offsetEuler.y, (float) offsetEuler.z);
            Vector3f reference = new Vector3f(
                (float) Math.toRadians(this.clip.pitch.get()),
                (float) Math.toRadians(this.clip.yaw.get()),
                (float) Math.toRadians(this.clip.roll.get())
            );

            Matrices.makeEulerContinuousZYX(euler, reference);

            UIFieldBinding.set(this.editor, this.clip.pitch, Math.toDegrees(euler.x));
            UIFieldBinding.set(this.editor, this.clip.yaw, Math.toDegrees(euler.y));
            UIFieldBinding.set(this.editor, this.clip.roll, Math.toDegrees(euler.z));
        }
    }
}
