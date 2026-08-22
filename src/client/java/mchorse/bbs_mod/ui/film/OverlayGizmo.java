package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.ui.film.clips.UIClip;
import mchorse.bbs_mod.ui.film.clips.UIImageClip;
import mchorse.bbs_mod.ui.film.clips.UISubtitleClip;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Film-preview gizmo for subtitle and image camera clips. Uses the same Y-down
 * ortho as the overlay itself (subtitle uses half the framebuffer), so the
 * handles sit flat on the plane instead of looking perspective-3D.
 */
public class OverlayGizmo
{
    public static boolean isOverlayClip(Clip clip)
    {
        return clip instanceof SubtitleClip || clip instanceof ImageClip;
    }

    public static UIPropTransform transformOf(UIClip<?> panel)
    {
        if (panel instanceof UISubtitleClip subtitle)
        {
            return subtitle.transform;
        }

        if (panel instanceof UIImageClip image)
        {
            return image.transform;
        }

        return null;
    }

    public static int spaceWidth(Clip clip)
    {
        int fb = Math.max(2, BBSRendering.getVideoWidth());

        return clip instanceof SubtitleClip ? Math.max(1, fb / 2) : fb;
    }

    public static int spaceHeight(Clip clip)
    {
        int fb = Math.max(2, BBSRendering.getVideoHeight());

        return clip instanceof SubtitleClip ? Math.max(1, fb / 2) : fb;
    }

    public static Camera camera(Clip clip)
    {
        int w = spaceWidth(clip);
        int h = spaceHeight(clip);
        float far = 10000F;
        Camera camera = new Camera();

        camera.fov = BBSSettings.getFov();
        camera.near = -far;
        camera.far = far;
        camera.position.set(0, 0, 0);
        camera.view.identity();
        camera.projection.identity().ortho(0, w, h, 0, -far, far);

        return camera;
    }

    public static void origin(Clip clip, Transform transform, Vector3f out)
    {
        int w = spaceWidth(clip);
        int h = spaceHeight(clip);
        float px;
        float py;

        if (clip instanceof ImageClip image)
        {
            Transform t = transform != null ? transform : image.transform.get();

            px = w * image.windowX.get() + t.translate.x;
            py = h * image.windowY.get() + t.translate.y;
        }
        else if (clip instanceof SubtitleClip subtitle)
        {
            Transform t = transform != null ? transform : subtitle.transform.get();

            px = w * subtitle.windowX.get() + subtitle.x.get() + t.translate.x;
            py = h * subtitle.windowY.get() + subtitle.y.get() + t.translate.y;
        }
        else
        {
            out.set(0F, 0F, 0F);

            return;
        }

        out.set(px, py, 0F);
    }

    public static Camera capture(Clip clip, Transform transform, boolean local)
    {
        Camera camera = camera(clip);
        Vector3f origin = new Vector3f();

        origin(clip, transform, origin);

        MatrixStack stack = new MatrixStack();

        stack.translate(origin.x, origin.y, origin.z);

        if (local && transform != null)
        {
            MatrixStackUtils.multiply(stack, new Matrix4f().set(transform.createRotationMatrix()));
        }

        Gizmo.INSTANCE.captureVisual(stack);

        return camera;
    }

    public static GizmoDrag buildDrag(Clip clip, UIPropTransform editor, Area viewport)
    {
        if (clip == null || editor == null || editor.getTransform() == null || viewport == null)
        {
            return null;
        }

        Transform transform = editor.getTransform();
        Camera camera = capture(clip, transform, editor.isLocal());
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, viewport);

        if (drag == null)
        {
            Vector3f origin = new Vector3f();

            origin(clip, transform, origin);
            drag = new GizmoDrag().setup(camera, viewport, origin);
        }

        drag.setJacobian(GizmoDrag.computeTranslateJacobian(transform, () ->
        {
            Vector3f sample = new Vector3f();

            origin(clip, transform, sample);

            return sample;
        }));
        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform, () -> worldMatrix(clip, transform)));

        return drag;
    }

    private static Matrix4f worldMatrix(Clip clip, Transform transform)
    {
        Vector3f origin = new Vector3f();

        origin(clip, transform, origin);

        Matrix4f matrix = new Matrix4f().translation(origin.x, origin.y, origin.z);

        if (transform != null)
        {
            matrix.mul(new Matrix4f().set(transform.createRotationMatrix()));
        }

        return matrix;
    }
}
