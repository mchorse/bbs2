package mchorse.bbs_mod.ui.utility.audio;

import mchorse.bbs_mod.BBSColors;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.AudioReader;
import mchorse.bbs_mod.audio.ColorCode;
import mchorse.bbs_mod.audio.ColorCodes;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.audio.SoundPlayer;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.audio.Waveform;
import mchorse.bbs_mod.audio.wav.WaveWriter;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.film.audio.UIAudioRecorder;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.context.UIColorContextMenu;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleBarContextMenu;
import mchorse.bbs_mod.ui.framework.elements.events.UIRemovedEvent;
import mchorse.bbs_mod.ui.framework.elements.input.color.UIColorPicker;
import mchorse.bbs_mod.ui.framework.elements.overlay.UINumberOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.UICrudContextMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.undo.UndoManager;

import java.io.File;

public class UIAudioEditor extends UIElement
{
    private static final Area AREA = new Area();
    private static final Area COLOR_ICON = new Area();

    private static Wave clipboard;
    private static double lastGain = 0D;

    private Link audio;
    private Wave wave;
    private Waveform waveform;
    private ColorCodes colorCodes = new ColorCodes();
    private float insertAt;
    private float selectAnchor;
    private float selectStart = -1F;
    private float selectEnd = -1F;
    private int selectClickX;

    private SoundBuffer buffer;
    private SoundPlayer player;

    private Scale scale = new Scale(this.area, ScrollDirection.HORIZONTAL);
    private int waveformHeight;

    private boolean navigating;
    private int dragging = -2;
    private int lastX;

    private ColorCode dragged;
    private ColorCode current;
    private UIColorPicker picker;

    private UndoManager<UIAudioEditor> undos = new UndoManager<>();
    private AudioEditorUndo.State pending;

    public UIAudioEditor()
    {
        this.waveformHeight = BBSSettings.audioWaveformHeight.get() * 2;

        this.context((menu) ->
        {
            if (this.waveform == null)
            {
                return;
            }

            menu.action(Icons.MICROPHONE, UIKeys.CAMERA_TIMELINE_CONTEXT_RECORD_MICROPHONE, this::record);
            menu.action(Icons.SOUND, UIKeys.AUDIO_CONTEXT_INSERT_SILENCE, this::insertSilence);

            if (this.hasSelection())
            {
                menu.action(Icons.GRAPH, UIKeys.AUDIO_CONTEXT_GAIN, this::promptGain);
                menu.action(Icons.IN, UIKeys.AUDIO_CONTEXT_FADE_IN, () -> this.fade(true));
                menu.action(Icons.OUT, UIKeys.AUDIO_CONTEXT_FADE_OUT, () -> this.fade(false));
                menu.action(Icons.REMOVE, UIKeys.AUDIO_CONTEXT_DELETE, Colors.RED, this::deleteSelection);
            }

            UISimpleBarContextMenu bar = new UISimpleBarContextMenu();

            if (this.hasSelection())
            {
                bar.icon(Icons.COPY, this::copy).tooltip(UIKeys.GENERAL_COPY);
            }

            if (clipboard != null)
            {
                bar.icon(Icons.PASTE, this::paste).tooltip(UIKeys.GENERAL_PASTE);
            }

            UICrudContextMenu crud = UICrudContextMenu.attach(bar)
                .add(UIKeys.AUDIO_CONTEXT_ADD, () ->
                {
                    this.beginEdit();
                    this.setCurrent(this.colorCodes.add((float) this.scale.from(this.getContext().mouseX)));
                    this.endEdit(false);
                });

            if (this.current != null)
            {
                bar.icon(Icons.COLOR, this::openColorMenu).tooltip(UIKeys.AUDIO_CONTEXT_COLOR);
                crud.remove(UIKeys.AUDIO_CONTEXT_REMOVE, () ->
                {
                    this.beginEdit();
                    this.colorCodes.remove(this.current);
                    this.setCurrent(null);
                    this.endEdit(false);
                });
            }

            menu.custom(bar);
        });

        this.keys().register(Keys.COPY, this::copy).inside().active(this::hasSelection).category(UIKeys.AUDIO_TITLE);
        this.keys().register(Keys.PASTE, this::paste).inside().active(() -> clipboard != null && this.isEditing()).category(UIKeys.AUDIO_TITLE);
        this.keys().register(Keys.DELETE, this::deleteSelection).inside().active(this::hasSelection).category(UIKeys.AUDIO_TITLE);
        this.keys().register(Keys.DESELECT, this::clearSelection).inside().active(this::hasSelection).category(UIKeys.AUDIO_TITLE);
        this.keys().register(Keys.AUDIO_GAIN, this::promptGain).inside().active(this::hasSelection).category(UIKeys.AUDIO_TITLE);
        this.keys().register(Keys.AUDIO_FADE_IN, () -> this.fade(true)).inside().active(this::hasSelection).category(UIKeys.AUDIO_TITLE);
        this.keys().register(Keys.AUDIO_FADE_OUT, () -> this.fade(false)).inside().active(this::hasSelection).category(UIKeys.AUDIO_TITLE);
    }

    public boolean isEditing()
    {
        return this.waveform != null;
    }

    public SoundPlayer getPlayer()
    {
        return this.player;
    }

    public void togglePlayback()
    {
        if (this.player == null)
        {
            return;
        }

        if (!this.player.isPlaying())
        {
            this.player.play();
        }
        else
        {
            this.player.pause();
        }
    }

    public Link getAudio()
    {
        return this.audio;
    }

    public ColorCodes getColorCodes()
    {
        return this.colorCodes;
    }

    private boolean hasSelection()
    {
        return this.selectStart >= 0F && Math.abs(this.selectEnd - this.selectStart) > 0.001F;
    }

    private float selectionFrom()
    {
        return Math.min(this.selectStart, this.selectEnd);
    }

    private float selectionTo()
    {
        return Math.max(this.selectStart, this.selectEnd);
    }

    private void clearSelection()
    {
        this.selectStart = -1F;
        this.selectEnd = -1F;
    }

    private void scrubTo(float time)
    {
        if (this.player == null)
        {
            return;
        }

        if (this.player.isStopped())
        {
            this.player.play();
            this.player.pause();
        }

        this.player.setPlaybackPosition(time);
    }

    private void copy()
    {
        if (this.wave == null || !this.hasSelection())
        {
            return;
        }

        Wave excerpt = this.wave.excerpt(this.selectionFrom(), this.selectionTo());

        if (excerpt.data.length > 0)
        {
            clipboard = excerpt;
        }
    }

    private void paste()
    {
        if (this.wave == null || this.audio == null || clipboard == null || clipboard.data.length == 0)
        {
            return;
        }

        float at = this.hasSelection() ? this.selectionFrom() : (this.player == null ? 0F : this.player.getPlaybackPosition());
        float to = this.hasSelection() ? this.selectionTo() : at;
        boolean replace = this.hasSelection();
        Wave result = this.wave;

        this.beginEdit();

        if (replace)
        {
            result = result.remove(at, to);
        }

        float oldDuration = result.getDuration();

        result = result.insert(clipboard, at);

        float inserted = result.getDuration() - oldDuration;

        if (!this.writeAndReload(result, at + inserted))
        {
            return;
        }

        if (replace)
        {
            this.colorCodes.delete(at, to);
        }

        this.colorCodes.shift(at, inserted);
        this.selectStart = at;
        this.selectEnd = at + inserted;
        this.endEdit(false);
    }

    private void promptGain()
    {
        if (this.wave == null || this.audio == null || !this.hasSelection())
        {
            return;
        }

        UINumberOverlayPanel panel = new UINumberOverlayPanel(UIKeys.AUDIO_CONTEXT_GAIN, UIKeys.AUDIO_CONTEXT_GAIN_DESCRIPTION, (n) ->
        {
            lastGain = n;

            float linear = (float) Math.pow(10D, n / 20D);

            this.applySelection(this.wave.gain(this.selectionFrom(), this.selectionTo(), linear, linear));
        });

        panel.value.limit(-60D, 24D).values(1D, 0.1D, 6D).setValue(lastGain);
        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void fade(boolean fadeIn)
    {
        if (this.wave == null || this.audio == null || !this.hasSelection())
        {
            return;
        }

        float from = this.selectionFrom();
        float to = this.selectionTo();

        this.applySelection(fadeIn ? this.wave.gain(from, to, 0F, 1F) : this.wave.gain(from, to, 1F, 0F));
    }

    private void applySelection(Wave result)
    {
        float cursor = this.player == null ? 0F : this.player.getPlaybackPosition();

        this.beginEdit();

        if (!this.writeAndReload(result, cursor))
        {
            return;
        }

        this.endEdit(false);
    }

    private void deleteSelection()
    {
        if (this.wave == null || this.audio == null || !this.hasSelection())
        {
            return;
        }

        float from = this.selectionFrom();
        float to = this.selectionTo();

        this.beginEdit();

        if (!this.writeAndReload(this.wave.remove(from, to), from))
        {
            return;
        }

        this.colorCodes.delete(from, to);
        this.clearSelection();
        this.endEdit(false);
    }

    private void insertSilence()
    {
        if (this.wave == null || this.audio == null)
        {
            return;
        }

        if (this.hasSelection())
        {
            this.replaceSelectionWithSilence();

            return;
        }

        UINumberOverlayPanel panel = new UINumberOverlayPanel(UIKeys.AUDIO_CONTEXT_INSERT_SILENCE, UIKeys.AUDIO_CONTEXT_INSERT_SILENCE_DESCRIPTION, (n) ->
        {
            this.insertSilenceAt(this.player == null ? 0F : this.player.getPlaybackPosition(), n.floatValue());
        });

        panel.value.limit(0.01D, 3600D).values(1D, 0.1D, 0.5D).setValue(1D);
        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void replaceSelectionWithSilence()
    {
        float from = this.selectionFrom();
        float to = this.selectionTo();
        float duration = to - from;

        if (duration <= 0F)
        {
            return;
        }

        this.beginEdit();

        Wave result = this.wave.remove(from, to).insert(this.wave.silence(duration), from);

        if (!this.writeAndReload(result, from))
        {
            return;
        }

        this.endEdit(false);
    }

    private void insertSilenceAt(float at, float duration)
    {
        if (this.wave == null || this.audio == null || duration <= 0F)
        {
            return;
        }

        this.beginEdit();

        if (!this.writeAndReload(this.wave.insert(this.wave.silence(duration), at), at))
        {
            return;
        }

        this.colorCodes.shift(at, duration);
        this.endEdit(false);
    }

    private boolean writeAndReload(Wave result, float cursor)
    {
        try
        {
            this.writeWave(result);
        }
        catch (Exception e)
        {
            this.pending = null;
            e.printStackTrace();

            return false;
        }

        this.loadWave(result, cursor, false);
        BBSModClient.getSounds().deleteSound(this.audio);

        return true;
    }

    private void openColorMenu()
    {
        if (this.current == null)
        {
            return;
        }

        this.closeColorPicker();
        this.beginEdit();

        UIColorContextMenu menu = new UIColorContextMenu(UIColorContextMenu.PRESETS, this.current.color, (color) ->
        {
            if (this.current == null || color == null)
            {
                return;
            }

            this.current.color = color.getRGBColor();
        });

        menu.getEvents().register(UIRemovedEvent.class, (e) -> this.endEdit(false));
        this.getContext().replaceContextMenu(menu);
    }

    private void openColorPicker(ColorCode code)
    {
        if (code == null)
        {
            return;
        }

        this.closeColorPicker();
        this.setCurrent(code);
        this.beginEdit();

        UIContext context = this.getContext();

        this.picker = new UIColorPicker((c) ->
        {
            if (this.current != null)
            {
                this.current.color = c;
            }
        });
        this.picker.setColor(code.color);
        this.picker.getEvents().register(UIRemovedEvent.class, (e) ->
        {
            this.endEdit(false);
            this.picker = null;
        });

        context.menu.overlay.add(this.picker);
        this.picker.setup(context.mouseX(), context.mouseY());
        this.picker.bounds(context.menu.main, 2);
        this.picker.resize();
    }

    private void closeColorPicker()
    {
        if (this.picker != null)
        {
            this.picker.removeFromParent();
        }
    }

    private void setCurrent(ColorCode code)
    {
        if (this.current != code)
        {
            this.closeColorPicker();
        }

        this.current = code;
    }

    public void undo()
    {
        if (!this.isEditing())
        {
            return;
        }

        this.endEdit(false);

        if (this.undos.undo(this))
        {
            UIUtils.playClick();
        }
    }

    public void redo()
    {
        if (!this.isEditing())
        {
            return;
        }

        this.endEdit(false);

        if (this.undos.redo(this))
        {
            UIUtils.playClick();
        }
    }

    public void applyUndo(AudioEditorUndo undo, boolean redo)
    {
        AudioEditorUndo.State state = undo.getState(redo);

        this.colorCodes.set(state.codes);
        this.setCurrent(state.current >= 0 && state.current < this.colorCodes.size() ? this.colorCodes.get(state.current) : null);
        this.clearSelection();

        if (state.wave != null && state.wave != this.wave)
        {
            try
            {
                this.writeWave(state.wave);
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }

            this.loadWave(state.wave, state.cursor, false);
            BBSModClient.getSounds().deleteSound(this.audio);
        }
    }

    private void beginEdit()
    {
        if (this.pending == null)
        {
            this.pending = this.capture();
        }
    }

    private void endEdit(boolean mergeable)
    {
        if (this.pending == null)
        {
            return;
        }

        AudioEditorUndo undo = new AudioEditorUndo(this.pending, this.capture(), mergeable);

        this.pending = null;

        if (!undo.isEmpty())
        {
            this.undos.pushUndo(undo);
        }
    }

    private AudioEditorUndo.State capture()
    {
        return new AudioEditorUndo.State(
            this.colorCodes.copy(),
            this.wave,
            this.player == null ? 0F : this.player.getPlaybackPosition(),
            this.colorCodes.indexOf(this.current)
        );
    }

    public void setup(Link audio)
    {
        this.undos = new UndoManager<>();
        this.pending = null;
        this.colorCodes.clear();
        this.setCurrent(null);
        this.clearSelection();
        this.delete();

        if (audio == null)
        {
            this.audio = null;

            return;
        }

        try
        {
            Wave wave = AudioReader.read(BBSMod.getProvider(), audio);

            if (wave.getBytesPerSample() > 2)
            {
                wave = wave.convertTo16();
            }

            ColorCodes colorCodes = BBSModClient.getSounds().readColorCodes(audio);

            this.audio = audio;
            this.loadWave(wave, 0F, true);

            if (colorCodes != null)
            {
                this.colorCodes.set(colorCodes);
            }

            this.setCurrent(null);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private void record()
    {
        if (this.player != null && this.player.isPlaying())
        {
            this.togglePlayback();
        }

        this.insertAt = this.player == null ? 0F : this.player.getPlaybackPosition();

        UIAudioRecorder.start(this.getContext(), this::insertRecording);
    }

    private void insertRecording(Wave recorded)
    {
        if (this.wave == null || this.audio == null)
        {
            return;
        }

        float oldDuration = this.wave.getDuration();
        Wave result = this.wave.insert(recorded, this.insertAt);
        float inserted = result.getDuration() - oldDuration;

        this.beginEdit();

        if (!this.writeAndReload(result, this.insertAt + inserted))
        {
            return;
        }

        this.colorCodes.shift(this.insertAt, inserted);
        this.clearSelection();
        this.endEdit(false);
    }

    private void writeWave(Wave wave) throws Exception
    {
        File file = BBSMod.getProvider().getFile(this.audio);

        if (file == null)
        {
            throw new Exception();
        }

        Link audio = this.audio;

        if (!file.getName().toLowerCase().endsWith(".wav"))
        {
            file = new File(file.getParentFile(), StringUtils.replaceExtension(file.getName(), "wav"));
            audio = new Link(this.audio.source, StringUtils.replaceExtension(this.audio.path, "wav"));
        }

        WaveWriter.write(file, wave);
        this.audio = audio;
    }

    private void loadWave(Wave wave, float cursor, boolean fit)
    {
        double zoom = this.scale.getZoom();
        double shift = this.scale.getShift();

        this.delete();

        this.wave = wave;
        this.waveform = new Waveform();
        this.waveform.populateEditor(wave, BBSSettings.audioWaveformHeight.get());
        this.buffer = new SoundBuffer(null, wave, this.waveform);
        this.player = new SoundPlayer(this.buffer);

        this.player.setRelative(true);
        this.player.play();
        this.player.pause();
        this.player.setPlaybackPosition(cursor);

        if (fit)
        {
            this.scale.viewOffset(0F, wave.getDuration(), 20);
        }
        else
        {
            this.scale.setZoom(zoom);
            this.scale.setShift(shift);
        }
    }

    public void delete()
    {
        if (this.waveform != null)
        {
            this.waveform.delete();
            this.waveform = null;
        }

        if (this.player != null)
        {
            this.player.delete();
            this.player = null;
        }

        if (this.buffer != null)
        {
            this.buffer.delete();
            this.buffer = null;
        }

        this.wave = null;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (this.area.isInside(context))
        {
            if (context.mouseButton == 0)
            {
                if (Window.isCtrlPressed())
                {
                    this.beginEdit();
                    this.dragged = this.colorCodes.add((float) this.scale.from(this.getContext().mouseX));
                    this.setCurrent(this.dragged);

                    return true;
                }

                if (!Window.isShiftPressed())
                {
                    if (this.current != null)
                    {
                        Area codeArea = this.getColorCodeArea(this.current);

                        if (this.getColorIconArea(codeArea).isInside(context))
                        {
                            this.openColorPicker(this.current);

                            return true;
                        }

                        if (codeArea.isInside(context))
                        {
                            this.beginEdit();
                            this.dragging = this.getColorCodeHandle(context, codeArea);

                            return true;
                        }
                    }

                    for (ColorCode code : this.colorCodes)
                    {
                        Area codeArea = this.getColorCodeArea(code);

                        if (codeArea.isInside(context))
                        {
                            this.setCurrent(code);
                            this.beginEdit();
                            this.dragging = this.getColorCodeHandle(context, codeArea);

                            return true;
                        }
                    }
                }

                float time = (float) this.scale.from(context.mouseX);

                this.setCurrent(null);

                if (Window.isShiftPressed())
                {
                    this.dragging = -3;
                    this.selectAnchor = time;
                    this.selectClickX = context.mouseX;
                    this.scrubTo(time);
                }
                else
                {
                    this.dragging = -1;
                    this.scrubTo(time);
                }
            }
            else if (context.mouseButton == 2)
            {
                this.navigating = true;
            }

            return context.mouseButton != 1;
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        if (this.dragging == -3)
        {
            float min = 2F / (float) this.scale.getZoom();
            boolean noMove = Math.abs(context.mouseX - this.selectClickX) < 2;

            if (noMove || !this.hasSelection() || Math.abs(this.selectEnd - this.selectStart) < min)
            {
                this.clearSelection();
            }
        }

        this.dragged = null;
        this.navigating = false;
        this.dragging = -2;
        this.endEdit(false);

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context))
        {
            if (context.mouseWheel != 0D)
            {
                if (Window.isCtrlPressed())
                {
                    int step = Window.isShiftPressed() ? 20 : 8;
                    int max = Math.max(8, this.area.h);

                    this.waveformHeight = MathUtils.clamp(this.waveformHeight + (int) Math.copySign(step, context.mouseWheel), 8, max);
                }
                else
                {
                    this.scale.zoomAnchor(Scale.getAnchorX(context, this.area), Math.copySign(this.scale.getZoomFactor(), context.mouseWheel));
                }
            }

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        this.handleMouse(context);
        this.renderAudio(context);
    }

    private void handleMouse(UIContext context)
    {
        if (this.dragged != null)
        {
            this.dragged.end = (float) this.scale.from(context.mouseX);
        }
        else
        {
            float zoom = (float) this.scale.getZoom();

            if (this.navigating)
            {
                int mouseX = context.mouseX;
                double offset = (mouseX - lastX) / zoom;

                this.scale.setShift(this.scale.getShift() - offset);
            }
            else if (this.dragging >= 0)
            {
                int mouseX = context.mouseX;
                float offset = (mouseX - lastX) / zoom;

                if (this.dragging == 0 || this.dragging == 1) this.current.start = MathUtils.clamp(this.current.start + offset, 0, this.current.end - 6F / zoom);
                if (this.dragging == 0 || this.dragging == 2) this.current.end = MathUtils.clamp(this.current.end + offset, this.current.start + 6F / zoom, Float.MAX_VALUE);
            }
            else if (this.dragging == -1)
            {
                this.scrubTo((float) this.scale.from(context.mouseX));
            }
            else if (this.dragging == -3)
            {
                float time = (float) this.scale.from(context.mouseX);

                if (this.wave != null)
                {
                    time = MathUtils.clamp(time, 0F, this.wave.getDuration());
                }

                this.selectStart = this.selectAnchor;
                this.selectEnd = time;
            }
        }

        this.lastX = context.mouseX;
    }

    private void renderAudio(UIContext context)
    {
        context.batcher.clip(this.area, context);
        this.area.render(context.batcher, BBSColors.a75());

        int leftEdge = (int) this.scale.to(0D);
        int rightEdge = this.wave == null ? leftEdge : (int) this.scale.to(this.wave.getDuration());

        if (leftEdge > this.area.x)
        {
            context.batcher.box(this.area.x, this.area.y, Math.min(leftEdge, this.area.ex()), this.area.ey(), BBSColors.a50());
        }

        if (rightEdge < this.area.ex())
        {
            context.batcher.box(Math.max(rightEdge, this.area.x), this.area.y, this.area.ex(), this.area.ey(), BBSColors.a50());
        }

        if (this.waveform == null)
        {
            context.batcher.unclip(context);

            return;
        }

        float time = this.player.getPlaybackPosition();
        int cursorX = (int) this.scale.to(time);
        int y = this.area.my(this.waveformHeight);
        int x1 = Math.max(this.area.x, leftEdge);
        int x2 = Math.min(this.area.ex(), rightEdge);

        if (x2 > x1)
        {
            this.waveform.renderView(context.batcher, this.wave, Colors.WHITE, x1, y, x2 - x1, this.waveformHeight, (float) this.scale.from(x1), (float) this.scale.from(x2));
        }

        if (this.hasSelection())
        {
            UIClips.renderLoopingRegion(context, (int) this.scale.to(this.selectionFrom()), (int) this.scale.to(this.selectionTo()), this.area.y, this.area.ey(), this.area, 1F);
        }

        for (ColorCode code : this.colorCodes)
        {
            if (code != this.current)
            {
                this.renderColorCode(context, code, false);
            }
        }

        if (this.current != null)
        {
            this.renderColorCode(context, this.current, true);
        }

        UIClips.renderCursor(context, String.format("%.1f/%.1f", time, waveform.getDuration()), this.area, cursorX);

        context.batcher.unclip(context);
    }

    private void renderColorCode(UIContext context, ColorCode code, boolean selected)
    {
        Area codeArea = this.getColorCodeArea(code);
        int codeHandler = this.getColorCodeHandle(context, codeArea);
        float a = codeArea.isInside(context) ? 0.5F : 0.33F;
        float time = this.player == null ? 0F : this.player.getPlaybackPosition();
        boolean playing = time >= code.start && time <= code.end;

        context.batcher.gradientVBox(codeArea.x, codeArea.y, codeArea.ex(), codeArea.ey(), Colors.setA(code.color, a), Colors.setA(code.color, a + 0.25F));

        if (selected || playing)
        {
            context.batcher.outline(codeArea.x, codeArea.y, codeArea.ex(), codeArea.ey(), selected ? Colors.WHITE : Colors.ACTIVE | Colors.A100);
        }

        if (selected)
        {
            if (codeHandler == 1 || this.dragging == 1)
            {
                context.batcher.icon(Icons.CLIP_HANLDE_LEFT, Colors.WHITE, codeArea.x, codeArea.y + 10, 0F, 0.5F);
            }
            else if (codeHandler == 2 || this.dragging == 2)
            {
                context.batcher.icon(Icons.CLIP_HANLDE_RIGHT, Colors.WHITE, codeArea.ex(), codeArea.y + 10, 1F, 0.5F);
            }

            if (this.dragging == -2 && this.dragged == null && !Window.isShiftPressed() && !Window.isCtrlPressed() && codeArea.isInside(context))
            {
                Area icon = this.getColorIconArea(codeArea);
                float iconAlpha = icon.isInside(context) ? 0.75F : 0.5F;

                context.batcher.icon(Icons.COLOR, Colors.setA(Colors.WHITE, iconAlpha), icon.x, icon.y);
            }
        }
    }

    private Area getColorCodeArea(ColorCode code)
    {
        int y = this.area.my(this.waveformHeight);

        AREA.set(
            (int) this.scale.to(code.start), y,
            (int) (this.scale.to(code.end) - this.scale.to(code.start)), this.waveformHeight
        );

        return AREA;
    }

    private Area getColorIconArea(Area codeArea)
    {
        COLOR_ICON.set(
            codeArea.mx() - Icons.COLOR.w / 2,
            codeArea.my() - Icons.COLOR.h / 2,
            Icons.COLOR.w,
            Icons.COLOR.h
        );

        return COLOR_ICON;
    }

    private int getColorCodeHandle(UIContext context, Area area)
    {
        if (!area.isInside(context))
        {
            return -1;
        }

        if (context.mouseX < area.x + 10)
        {
            return 1;
        }
        else if (context.mouseX >= area.ex() - 10)
        {
            return 2;
        }

        return 0;
    }
}