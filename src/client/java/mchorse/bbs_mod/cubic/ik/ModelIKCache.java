package mchorse.bbs_mod.cubic.ik;

import com.github.bsideup.jabel.Desugar;
import java.util.Objects;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class ModelIKCache
{
    private static final WeakHashMap<MapType, EmbeddedCompiled> EMBEDDED = new WeakHashMap<>();

    private ModelIKCache()
    {}

    public static void clear()
    {
        EMBEDDED.clear();
    }

    public static Compiled getFromData(IModel model, MapType data)
    {
        if (model == null || data == null)
        {
            return null;
        }

        EmbeddedCompiled cached = EMBEDDED.get(data);

        if (cached != null && cached.model == model)
        {
            return new Compiled(cached.chains, cached.controllers, cached.colors);
        }

        ModelIKConfig config = ModelIKIO.fromData(data);
        List<CompiledChain> compiled = compile(model, config);
        List<String> controllers = compileControllers(model, config);
        Map<String, Integer> colors = config == null || config.colors() == null ? Collections.emptyMap() : config.colors();

        EmbeddedCompiled next = new EmbeddedCompiled(model, compiled, controllers, colors);
        EMBEDDED.put(data, next);

        return new Compiled(compiled, controllers, colors);
    }

    private static List<String> compileControllers(IModel model, ModelIKConfig config)
    {
        if (config == null || config.controllers() == null || config.controllers().isEmpty())
        {
            return Collections.emptyList();
        }

        List<String> out = new ArrayList<>(config.controllers().size());

        for (String controller : config.controllers())
        {
            if (model.getAllGroupKeys().contains(controller))
            {
                out.add(controller);
            }
        }

        return out;
    }

    private static List<CompiledChain> compile(IModel model, ModelIKConfig config)
    {
        if (config == null || config.chains() == null || config.chains().isEmpty())
        {
            return Collections.emptyList();
        }

        List<CompiledChain> out = new ArrayList<>(config.chains().size());

        for (ModelIKConfig.Chain chain : config.chains())
        {
            if (chain == null)
            {
                continue;
            }

            if (!chain.enabled())
            {
                continue;
            }

            if (!model.getAllGroupKeys().contains(chain.tip()) || !model.getAllGroupKeys().contains(chain.target()))
            {
                continue;
            }

            List<String> chainIds = buildChainIds(model, chain.tip(), chain.chainLength());

            if (chainIds.size() < 2)
            {
                continue;
            }

            /* A pole target that does not resolve to a real bone falls back to
             * the automatic hinge (an empty pole target), so a stale reference
             * never breaks the chain. */
            String poleTarget = chain.poleTarget();

            if (poleTarget != null && !poleTarget.isEmpty() && !model.getAllGroupKeys().contains(poleTarget))
            {
                poleTarget = "";
            }

            out.add(new CompiledChain(chain.tip(), chain.target(), chain.pole(), poleTarget, chain.poleAngle(), chain.softness(), chain.weight(), chain.tipRotation(), chain.depenetrate(), chainIds));
        }

        return out;
    }

    /**
     * Walks up the hierarchy from {@code tip}, collecting up to {@code chainLength}
     * bones ({@code 0} = all the way to the root), and returns them ordered
     * root-to-tip.
     */
    private static List<String> buildChainIds(IModel model, String tip, int chainLength)
    {
        List<String> list = new ArrayList<>();
        String group = tip;

        while (group != null && !group.isEmpty())
        {
            list.add(group);

            if (chainLength > 0 && list.size() >= chainLength)
            {
                break;
            }

            String parent = model.getParentGroupKey(group);

            if (parent == null || parent.equals(group))
            {
                break;
            }

            group = parent;
        }

        Collections.reverse(list);

        return list;
    }

    @Desugar
    public record CompiledChain(String tip, String target, boolean pole, String poleTarget, float poleAngle, float softness, float weight, boolean tipRotation, boolean depenetrate, List<String> chainRootToEffector)
    {

        @Override
        public boolean equals(Object object)
        {
            if (this == object)
            {
                return true;
            }

            if (!(object instanceof CompiledChain))
            {
                return false;
            }

            CompiledChain other = (CompiledChain) object;

            return Objects.equals(this.tip, other.tip)
                && Objects.equals(this.target, other.target)
                && this.pole == other.pole
                && Objects.equals(this.poleTarget, other.poleTarget)
                && Float.compare(this.poleAngle, other.poleAngle) == 0
                && Float.compare(this.softness, other.softness) == 0
                && Float.compare(this.weight, other.weight) == 0
                && this.tipRotation == other.tipRotation
                && this.depenetrate == other.depenetrate
                && Objects.equals(this.chainRootToEffector, other.chainRootToEffector);
        }
    }

    @Desugar
    public record Compiled(List<CompiledChain> chains, List<String> controllers, Map<String, Integer> colors)
    {
        public int color(String bone)
        {
            return this.colors.getOrDefault(bone, ModelIKConfig.DEFAULT_COLOR);
        }
    }

    @Desugar
    private record EmbeddedCompiled(IModel model, List<CompiledChain> chains, List<String> controllers, Map<String, Integer> colors)
    {}
}
