package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The per-bone config value: reading it, and folding pre-per-bone configs
 * (four parallel bone-keyed collections) into it. Getting the migration wrong
 * silently drops properties out of every model authored before the rework, so
 * it is pinned here.
 */
public class ValueBoneConfigsTest
{
    private static MapType legacy()
    {
        MapType data = new MapType();
        ListType hidden = new ListType();
        MapType phantoms = new MapType();
        MapType picking = new MapType();
        MapType opposites = new MapType();

        hidden.addString("body");
        hidden.addString("torso");

        phantoms.putString("pick_low_body", "");
        phantoms.putString("pick_head", "#ff8800");

        picking.putString("torso", "low_body");
        picking.putString("pick_low_body", "low_body");

        opposites.putString("left_arm", "right_arm");

        data.put("disabledBones", hidden);
        data.put("phantom_groups", phantoms);
        data.put("picking_overrides", picking);
        data.put("flipped_parts", opposites);

        return data;
    }

    private static ValueBoneConfigs migrated()
    {
        ValueBoneConfigs bones = new ValueBoneConfigs("bones");

        bones.migrate(legacy());

        return bones;
    }

    @Test
    public void migrateFoldsEveryLegacyCollectionOntoItsBone()
    {
        ValueBoneConfigs bones = migrated();

        assertTrue(bones.isHidden("body"));
        assertTrue(bones.isHidden("torso"));
        assertFalse(bones.isHidden("left_arm"));

        assertTrue(bones.getBone("pick_low_body").phantom);
        assertEquals(BoneConfig.DEFAULT_PHANTOM_COLOR, bones.getBone("pick_low_body").phantomColor);
        assertEquals(0xFF8800, bones.getBone("pick_head").phantomColor);

        assertEquals("low_body", bones.getPicking("torso"));
        assertEquals("low_body", bones.getPicking("pick_low_body"));
        assertEquals("head", bones.getPicking("head"));

        assertEquals(1, bones.getFlippedParts().size());
        assertEquals("right_arm", bones.getFlippedParts().get("left_arm"));
    }

    @Test
    public void migrateMergesPropertiesOfOneBoneIntoOneEntry()
    {
        BoneConfig torso = migrated().getBone("torso");

        assertTrue(torso.hidden);
        assertEquals("low_body", torso.picking);
        assertFalse(torso.phantom);
    }

    @Test
    public void migratedConfigSurvivesASaveAndLoadRoundTrip()
    {
        ValueBoneConfigs reloaded = new ValueBoneConfigs("bones");

        reloaded.fromData(migrated().toData());

        assertEquals(migrated().get().keySet(), reloaded.get().keySet());
        assertTrue(reloaded.isHidden("body"));
        assertEquals("low_body", reloaded.getPicking("torso"));
        assertEquals(0xFF8800, reloaded.getBone("pick_head").phantomColor);
        assertTrue(reloaded.getBone("pick_low_body").phantom);
        assertEquals(BoneConfig.DEFAULT_PHANTOM_COLOR, reloaded.getBone("pick_low_body").phantomColor);
        assertEquals("right_arm", reloaded.getBone("left_arm").opposite);
    }

    @Test
    public void bonesWithNothingConfiguredAreNeverStored()
    {
        ValueBoneConfigs bones = new ValueBoneConfigs("bones");

        bones.getOrCreate("head").hidden = true;
        bones.getOrCreate("head").hidden = false;
        bones.clean("head");

        assertTrue(bones.isEmpty());
        assertNull(bones.getBone("head"));
        assertTrue(bones.toData().asMap().keys().isEmpty());
    }

    @Test
    public void renameMovesTheEntryAndRetargetsWhatPointedAtIt()
    {
        ValueBoneConfigs bones = migrated();

        bones.rename("low_body", "hips");

        assertEquals("hips", bones.getPicking("torso"));
        assertEquals("hips", bones.getPicking("pick_low_body"));

        bones.rename("torso", "chest");

        assertNull(bones.getBone("torso"));
        assertTrue(bones.isHidden("chest"));
        assertEquals("hips", bones.getPicking("chest"));
    }

    @Test
    public void anAlreadyMigratedConfigIsLeftAlone()
    {
        ValueBoneConfigs bones = new ValueBoneConfigs("bones");
        MapType data = new MapType();
        MapType head = new MapType();

        head.putBool("hidden", true);
        data.put("head", head);

        bones.fromData(data);
        bones.migrate(new MapType());

        assertEquals(1, bones.get().size());
        assertTrue(bones.isHidden("head"));
    }
}
