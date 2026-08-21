package mchorse.bbs_mod.settings.values.ui.layout;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.MathUtils;

public class SplitterNode extends EditorLayoutNode {
    /**
     * true = horizontal (split by height), false = vertical (split by width).
     */
    private final boolean horizontal;
    private float ratio;
    private final EditorLayoutNode first;
    private final EditorLayoutNode second;

    public SplitterNode(boolean horizontal, float ratio, EditorLayoutNode first, EditorLayoutNode second) {
        this.horizontal = horizontal;
        this.ratio = MathUtils.clamp(ratio, 0.05F, 0.95F);
        this.first = first;
        this.second = second;
    }

    public boolean isHorizontal() {
        return this.horizontal;
    }

    public float getRatio() {
        return this.ratio;
    }

    public void setRatio(float ratio) {
        this.ratio = MathUtils.clamp(ratio, 0.05F, 0.95F);
    }

    public EditorLayoutNode getFirst() {
        return this.first;
    }

    public EditorLayoutNode getSecond() {
        return this.second;
    }

    @Override
    public BaseType toData() {
        MapType map = new MapType();
        map.putString("type", TYPE_SPLITTER);
        map.putString("dir", this.horizontal ? DIR_H : DIR_V);
        map.putFloat("ratio", this.ratio);
        map.put("first", this.first.toData());
        map.put("second", this.second.toData());
        return map;
    }
}
