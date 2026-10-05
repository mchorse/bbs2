package mchorse.bbs_mod.utils.keyframes.factories;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashMap;
import java.util.Map;

public class KeyframeFactories
{
    public static final Logger LOGGER = LogManager.getLogger("BBS");
    public static final Map<String, IKeyframeFactory> FACTORIES = new HashMap<>();

    public static final ColorKeyframeFactory COLOR = new ColorKeyframeFactory();
    public static final TransformKeyframeFactory TRANSFORM = new TransformKeyframeFactory();
    public static final PoseTransformKeyframeFactory POSE_TRANSFORM = new PoseTransformKeyframeFactory();
    public static final PoseKeyframeFactory POSE = new PoseKeyframeFactory();
    public static final IKKeyframeFactory IK = new IKKeyframeFactory();
    public static final PhysicsKeyframeFactory PHYSICS = new PhysicsKeyframeFactory();
    public static final WindKeyframeFactory WIND = new WindKeyframeFactory();
    public static final BooleanKeyframeFactory BOOLEAN = new BooleanKeyframeFactory();
    public static final StringKeyframeFactory STRING = new StringKeyframeFactory();
    public static final FloatKeyframeFactory FLOAT = new FloatKeyframeFactory();
    public static final DoubleKeyframeFactory DOUBLE = new DoubleKeyframeFactory();
    public static final IntegerKeyframeFactory INTEGER = new IntegerKeyframeFactory();
    public static final LongKeyframeFactory LONG = new LongKeyframeFactory();
    public static final LinkKeyframeFactory LINK = new LinkKeyframeFactory();
    public static final MolangKeyframeFactory MOLANG = new MolangKeyframeFactory();
    public static final MolangVectorKeyframeFactory MOLANG_VECTOR = new MolangVectorKeyframeFactory(0D);
    public static final MolangVectorKeyframeFactory MOLANG_VECTOR_SCALE = new MolangVectorKeyframeFactory(1D);
    public static final AnchorKeyframeFactory ANCHOR = new AnchorKeyframeFactory();
    public static final BlockStateKeyframeFactory BLOCK_STATE = new BlockStateKeyframeFactory();
    public static final ItemStackKeyframeFactory ITEM_STACK = new ItemStackKeyframeFactory();
    public static final ActionsConfigKeyframeFactory ACTIONS_CONFIG = new ActionsConfigKeyframeFactory();
    public static final ShapeKeysKeyframeFactory SHAPE_KEYS = new ShapeKeysKeyframeFactory();
    public static final ParticleSettingsKeyframeFactory PARTICLE_SETTINGS = new ParticleSettingsKeyframeFactory();

    public static boolean isNumeric(IKeyframeFactory factory)
    {
        return factory instanceof DoubleKeyframeFactory
            || factory instanceof FloatKeyframeFactory
            || factory instanceof IntegerKeyframeFactory
            || factory instanceof LongKeyframeFactory;
    }

    public static boolean isTransform(IKeyframeFactory factory)
    {
        return factory instanceof TransformKeyframeFactory
            || factory instanceof PoseTransformKeyframeFactory;
    }

    public static boolean isColor(IKeyframeFactory factory)
    {
        return factory instanceof ColorKeyframeFactory;
    }

    static
    {
        FACTORIES.put("color", COLOR);
        FACTORIES.put("transform", TRANSFORM);
        FACTORIES.put("pose_transform", POSE_TRANSFORM);
        FACTORIES.put("pose", POSE);
        FACTORIES.put("ik", IK);
        FACTORIES.put("physics", PHYSICS);
        FACTORIES.put("wind", WIND);
        FACTORIES.put("boolean", BOOLEAN);
        FACTORIES.put("string", STRING);
        FACTORIES.put("float", FLOAT);
        FACTORIES.put("double", DOUBLE);
        FACTORIES.put("integer", INTEGER);
        FACTORIES.put("long", LONG);
        FACTORIES.put("link", LINK);
        FACTORIES.put("molang", MOLANG);
        FACTORIES.put("molang_vector", MOLANG_VECTOR);
        FACTORIES.put("molang_vector_scale", MOLANG_VECTOR_SCALE);
        FACTORIES.put("anchor", ANCHOR);
        FACTORIES.put("block_state", BLOCK_STATE);
        FACTORIES.put("item_stack", ITEM_STACK);
        FACTORIES.put("actions_config", ACTIONS_CONFIG);
        FACTORIES.put("shape_keys", SHAPE_KEYS);
        FACTORIES.put("particle_settings", PARTICLE_SETTINGS);
    }
}
