package mchorse.bbs_mod.ui.utility.audio;

import mchorse.bbs_mod.audio.ColorCode;
import mchorse.bbs_mod.audio.Wave;
import mchorse.bbs_mod.utils.undo.IUndo;

import java.util.List;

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
        return this.before.wave == this.after.wave && sameCodes(this.before.codes, this.after.codes);
    }

    public State getState(boolean redo)
    {
        return redo ? this.after : this.before;
    }

    private static boolean sameCodes(List<ColorCode> a, List<ColorCode> b)
    {
        if (a.size() != b.size())
        {
            return false;
        }

        for (int i = 0; i < a.size(); i++)
        {
            ColorCode left = a.get(i);
            ColorCode right = b.get(i);

            if (left.start != right.start || left.end != right.end || left.color != right.color)
            {
                return false;
            }
        }

        return true;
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
        public final List<ColorCode> codes;
        public final Wave wave;
        public final float cursor;
        public final int current;

        public State(List<ColorCode> codes, Wave wave, float cursor, int current)
        {
            this.codes = codes;
            this.wave = wave;
            this.cursor = cursor;
            this.current = current;
        }
    }
}
