package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.joml.Vectors;
import org.joml.Vector2i;

import java.util.function.BooleanSupplier;

/**
 * Binds the video/preview settings to {@link BBSRendering}'s fake window size for the
 * film editor. This is application logic (settings → renderer), kept out of the panel:
 * the panel owns <em>when</em> to re-apply (resize, layout, settings changes), this owns
 * the <em>math</em> of which resolution the preview or export should run at.
 */
public class FilmPreviewSizer
{
    private static final int PREVIEW_MODE_EXPORT = 0;
    private static final int PREVIEW_MODE_CUSTOM = 1;

    private final UIFilmPreview preview;
    private final UIFilmRecorder recorder;
    private final BooleanSupplier cameraEditorVisible;

    public FilmPreviewSizer(UIFilmPreview preview, UIFilmRecorder recorder, BooleanSupplier cameraEditorVisible)
    {
        this.preview = preview;
        this.recorder = recorder;
        this.cameraEditorVisible = cameraEditorVisible;
    }

    /**
     * Sets BBS fake window size to export resolution (from video settings).
     * Use when starting record, or when entering F1 fullscreen in film panel.
     */
    public static void applyExportSize()
    {
        int w = Math.max(2, BBSSettings.videoWidth.get());
        int h = Math.max(2, BBSSettings.videoHeight.get());
        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;
        BBSRendering.setCustomSize(true, w, h);
    }

    /**
     * Applies the preview or export size to BBSRendering. When the camera editor is
     * visible, uses export resolution so the preview matches export proportions.
     * Otherwise uses the UI preview area size. Called when the user finishes resizing
     * the preview, when the panel is laid out, and when switching to/from camera editor.
     */
    public void apply()
    {
        if (this.recorder.isExporting())
        {
            return;
        }

        int w;
        int h;

        int previewMode = BBSSettings.editorPreviewSizeMode.get();

        if (previewMode == PREVIEW_MODE_EXPORT)
        {
            w = Math.max(2, BBSSettings.videoWidth.get());
            h = Math.max(2, BBSSettings.videoHeight.get());
        }
        else if (previewMode == PREVIEW_MODE_CUSTOM)
        {
            w = Math.max(2, BBSSettings.editorPreviewCustomWidth.get());
            h = Math.max(2, BBSSettings.editorPreviewCustomHeight.get());
        }
        else
        {
            float scale = BBSSettings.editorPreviewResolutionScale.get();

            if (this.cameraEditorVisible.getAsBoolean())
            {
                int previewW = Math.max(2, this.preview.area.w);
                int previewH = Math.max(2, this.preview.area.h);
                int exportW = Math.max(2, BBSSettings.videoWidth.get());
                int exportH = Math.max(2, BBSSettings.videoHeight.get());
                Vector2i resized = Vectors.resize(exportW / (float) exportH, previewW, previewH);

                w = Math.max(2, (int) (resized.x * scale));
                h = Math.max(2, (int) (resized.y * scale));
            }
            else
            {
                int previewW = this.preview.area.w;
                int previewH = this.preview.area.h;
                w = Math.max(2, (int) (previewW * scale));
                h = Math.max(2, (int) (previewH * scale));
            }
        }

        if (w % 2 != 0) w++;
        if (h % 2 != 0) h++;

        boolean applied = w != BBSRendering.getVideoWidth() || h != BBSRendering.getVideoHeight();

        if (applied)
        {
            BBSRendering.setCustomSize(true, w, h);
        }
    }
}
