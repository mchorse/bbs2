package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.layout.EditorLayoutNode;
import mchorse.bbs_mod.settings.values.ui.layout.EditorLayoutUtils;
import mchorse.bbs_mod.settings.values.ui.layout.SplitterNode;
import mchorse.bbs_mod.utils.MathUtils;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

public class ValueEditorLayout extends BaseValue
{
    private final LayoutState filmLayout = new LayoutState(EditorLayoutUtils.defaultFilmLayout(), EditorLayoutUtils::defaultFilmLayout);
    private final EnumMap<FilmEditor, LayoutState> filmEditorLayouts = new EnumMap<>(FilmEditor.class);
    private boolean separateFilmLayouts;
    private final LayoutState particleLayout = new LayoutState(EditorLayoutUtils.defaultParticleLayout(), EditorLayoutUtils::defaultParticleLayout);
    private float stateEditorSizeV = 0.25F;

    public ValueEditorLayout(String id)
    {
        super(id);

        this.installDefaultFilmLayouts();
    }

    public EditorLayoutNode getFilmLayoutRoot(FilmEditor editor)
    {
        return this.getFilmLayoutState(editor, false).getRoot();
    }

    public void setFilmLayoutRoot(EditorLayoutNode root)
    {
        BaseValue.edit(this, (v) -> this.filmLayout.setRoot(root));
    }

    public void setFilmLayoutRoot(FilmEditor editor, EditorLayoutNode root)
    {
        if (!this.separateFilmLayouts)
        {
            this.setFilmLayoutRoot(root);

            return;
        }

        BaseValue.edit(this, (v) -> this.getFilmLayoutState(editor, true).setRoot(root));
    }

    public List<SplitterNode> getFilmSplitters(FilmEditor editor)
    {
        return this.getFilmLayoutState(editor, false).getSplitters();
    }

    public List<SplitterNode> getFilmSplittersForWrite(FilmEditor editor)
    {
        return this.getFilmLayoutState(editor, true).getSplitters();
    }

    public boolean isFilmLayoutsSeparate()
    {
        return this.separateFilmLayouts;
    }

    public void setFilmLayoutsSeparate(boolean separate, FilmEditor collapseTo)
    {
        if (separate == this.separateFilmLayouts)
        {
            return;
        }

        BaseValue.edit(this, (v) ->
        {
            if (!separate)
            {
                EditorLayoutNode current = copyFilmLayoutRoot(this.getFilmLayoutRoot(collapseTo));

                this.filmLayout.setRoot(current);
                this.filmEditorLayouts.clear();
            }

            this.separateFilmLayouts = separate;
        });
    }

    public void setStateEditorSizeV(float stateEditorSizeV)
    {
        BaseValue.edit(this, (v) -> this.stateEditorSizeV = stateEditorSizeV);
    }

    public float getStateEditorSizeV()
    {
        return MathUtils.clamp(this.stateEditorSizeV, 0.1F, 0.9F);
    }

    /* Particle editor layout (separate tree from the film editors). */

    public EditorLayoutNode getParticleLayoutRoot()
    {
        return this.particleLayout.getRoot();
    }

    public void setParticleLayoutRoot(EditorLayoutNode root)
    {
        BaseValue.edit(this, (v) -> this.particleLayout.setRoot(root));
    }

    public List<SplitterNode> getParticleSplitters()
    {
        return this.particleLayout.getSplitters();
    }

    @Override
    public BaseType toData()
    {
        MapType data = new MapType();

        this.putFilmLayoutData(data);
        data.put("particle_layout", this.particleLayout.getRoot().toData());
        data.putFloat("state_editor_size_v", this.stateEditorSizeV);

        return data;
    }

    public MapType toFilmLayoutData()
    {
        MapType data = new MapType();

        this.putFilmLayoutData(data);

        return data;
    }

    private void putFilmLayoutData(MapType data)
    {
        MapType filmEditorLayouts = new MapType();

        data.put("film_layout", this.filmLayout.getRoot().toData());

        for (FilmEditor editor : FilmEditor.values())
        {
            LayoutState state = this.filmEditorLayouts.get(editor);

            if (state != null)
            {
                filmEditorLayouts.put(editor.id, state.getRoot().toData());
            }
        }

        if (!filmEditorLayouts.isEmpty())
        {
            data.put("film_editor_layouts", filmEditorLayouts);
        }

        data.putBool("film_layouts_separate", this.separateFilmLayouts);
    }

    @Override
    public void fromData(BaseType data)
    {
        this.resetFilmLayouts();
        this.particleLayout.setRoot(EditorLayoutUtils.defaultParticleLayout());

        if (data.isMap())
        {
            MapType map = data.asMap();

            if (map.has("particle_layout"))
            {
                this.particleLayout.setRoot(EditorLayoutUtils.fromData(map.get("particle_layout")));
            }

            this.readFilmLayoutData(map);

            this.stateEditorSizeV = map.getFloat("state_editor_size_v", 0.25F);
        }
    }

    public void readFilmLayoutData(MapType map)
    {
        this.resetFilmLayouts();

        if (map.has("film_layout"))
        {
            EditorLayoutNode filmLayoutRoot = EditorLayoutUtils.fromData(map.get("film_layout"));

            if (filmLayoutRoot == null)
            {
                filmLayoutRoot = EditorLayoutUtils.defaultFilmLayout();
            }

            this.filmLayout.setRoot(filmLayoutRoot);
        }
        else
        {
            float mainV = map.getFloat("main_size_v", 0.66F);
            float editorV = map.getFloat("editor_size_v", 0.5F);
            EditorLayoutNode filmLayoutRoot = EditorLayoutUtils.defaultFilmLayout();

            if (filmLayoutRoot instanceof SplitterNode)
            {
                SplitterNode root = (SplitterNode) filmLayoutRoot;
                root.setRatio(MathUtils.clamp(mainV, 0.05F, 0.95F));
                EditorLayoutNode second = root.getSecond();
                if (second instanceof SplitterNode)
                {
                    ((SplitterNode) second).setRatio(MathUtils.clamp(editorV, 0.05F, 0.95F));
                }
            }

            this.filmLayout.setRoot(filmLayoutRoot);
        }

        MapType filmEditorLayouts = map.getMap("film_editor_layouts");

        for (FilmEditor editor : FilmEditor.values())
        {
            if (!filmEditorLayouts.has(editor.id))
            {
                continue;
            }

            EditorLayoutNode root = EditorLayoutUtils.fromData(filmEditorLayouts.get(editor.id));

            if (root != null)
            {
                this.filmEditorLayouts.put(editor, new LayoutState(root, EditorLayoutUtils::defaultFilmLayout));
            }
        }

        if (map.has("film_layouts_separate"))
        {
            this.separateFilmLayouts = map.getBool("film_layouts_separate");
        }
        else
        {
            MapType legacyBindings = map.getMap("film_editor_layout_bindings");

            for (FilmEditor editor : FilmEditor.values())
            {
                if (legacyBindings.getBool(editor.id))
                {
                    this.separateFilmLayouts = true;

                    break;
                }
            }
        }
    }

    public void applyFilmLayoutData(MapType map)
    {
        BaseValue.edit(this, (v) -> this.readFilmLayoutData(map));
    }

    private LayoutState getFilmLayoutState(FilmEditor editor, boolean forWrite)
    {
        if (!this.separateFilmLayouts || editor == null)
        {
            return this.filmLayout;
        }

        LayoutState state = this.filmEditorLayouts.get(editor);

        if (state == null && forWrite)
        {
            state = new LayoutState(copyFilmLayoutRoot(this.filmLayout.getRoot()), EditorLayoutUtils::defaultFilmLayout);
            this.filmEditorLayouts.put(editor, state);
        }

        return state == null ? this.filmLayout : state;
    }

    private void resetFilmLayouts()
    {
        this.filmLayout.setRoot(EditorLayoutUtils.defaultFilmLayout());
        this.filmEditorLayouts.clear();
        this.separateFilmLayouts = false;
    }

    public void resetFilmLayoutToDefault()
    {
        BaseValue.edit(this, (v) -> this.installDefaultFilmLayouts());
    }

    private void installDefaultFilmLayouts()
    {
        this.filmLayout.setRoot(EditorLayoutUtils.defaultFilmLayout());
        this.filmEditorLayouts.clear();
        this.filmEditorLayouts.put(FilmEditor.CAMERA, new LayoutState(EditorLayoutUtils.defaultFilmCameraLayout(), EditorLayoutUtils::defaultFilmCameraLayout));
        this.filmEditorLayouts.put(FilmEditor.REPLAY, new LayoutState(EditorLayoutUtils.defaultFilmReplayLayout(), EditorLayoutUtils::defaultFilmReplayLayout));
        this.separateFilmLayouts = true;
    }

    private static EditorLayoutNode copyFilmLayoutRoot(EditorLayoutNode root)
    {
        EditorLayoutNode copy = EditorLayoutUtils.fromData((root == null ? EditorLayoutUtils.defaultFilmLayout() : root).toData());

        return copy == null ? EditorLayoutUtils.defaultFilmLayout() : copy;
    }

    public enum FilmEditor
    {
        CAMERA("camera"),
        REPLAY("replay");

        public final String id;

        FilmEditor(String id)
        {
            this.id = id;
        }
    }

    private static class LayoutState
    {
        private EditorLayoutNode root;
        private final List<SplitterNode> splitters = new ArrayList<>();
        private final Supplier<EditorLayoutNode> defaultSupplier;

        public LayoutState(EditorLayoutNode root, Supplier<EditorLayoutNode> defaultSupplier)
        {
            this.defaultSupplier = defaultSupplier;
            this.setRoot(root);
        }

        public EditorLayoutNode getRoot()
        {
            return this.root;
        }

        public List<SplitterNode> getSplitters()
        {
            return this.splitters;
        }

        public void setRoot(EditorLayoutNode root)
        {
            this.root = root == null ? this.defaultSupplier.get() : root;
            this.splitters.clear();
            EditorLayoutUtils.collectSplitters(this.root, this.splitters);
        }
    }
}
