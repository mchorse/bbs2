package mchorse.bbs_mod.ui.utility.audio;

import mchorse.bbs_mod.audio.ColorCodes;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.utils.undo.IUndo;

public class AudioEditorUndo implements IUndo<UIAudioEditor>
{
    private final State before;
    private State after;
    private boolean mergeable;

    public AudioEditorUndo(State before, State after, boolean mergeable)
    {
        this.before = before;
        this.after = after;
        this.mergeable = mergeable;
    }

    public boolean isEmpty()
    {
        return this.before.wave == this.after.wave && this.before.codes.matches(this.after.codes);
    }

    public State getState(boolean redo)
    {
        return redo ? this.after : this.before;
    }

    @Override
    public IUndo<UIAudioEditor> noMerging()
    {
        this.mergeable = false;

        return this;
    }

    @Override
    public boolean isMergeable(IUndo<UIAudioEditor> undo)
    {
        return this.mergeable
            && undo instanceof AudioEditorUndo other
            && other.mergeable
            && this.before.wave == this.after.wave
            && other.before.wave == other.after.wave;
    }

    @Override
    public void merge(IUndo<UIAudioEditor> undo)
    {
        if (undo instanceof AudioEditorUndo other)
        {
            this.after = other.after;
        }
    }

    @Override
    public void undo(UIAudioEditor context)
    {
        context.applyUndo(this, false);
    }

    @Override
    public void redo(UIAudioEditor context)
    {
        context.applyUndo(this, true);
    }

    public static class State
    {
        public final ColorCodes codes;
        public final Wave wave;
        public final float cursor;
        public final int current;

        public State(ColorCodes codes, Wave wave, float cursor, int current)
        {
            this.codes = codes;
            this.wave = wave;
            this.cursor = cursor;
            this.current = current;
        }
    }
}
