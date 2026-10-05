package mchorse.bbs_mod.forms.renderers;

import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;

public enum FormRenderType
{
    MODEL_BLOCK, ENTITY, ITEM_FP, ITEM_TP, ITEM_INVENTORY, ITEM, PREVIEW;

    public static FormRenderType fromModelMode(TransformType mode)
    {
        if (mode == TransformType.FIRST_PERSON_LEFT_HAND || mode == TransformType.FIRST_PERSON_RIGHT_HAND)
        {
            return ITEM_FP;
        }
        else if (mode == TransformType.THIRD_PERSON_LEFT_HAND || mode == TransformType.THIRD_PERSON_RIGHT_HAND)
        {
            return ITEM_TP;
        }
        else if (mode == TransformType.GROUND)
        {
            return ITEM;
        }
        else if (mode == TransformType.GUI)
        {
            return ITEM_INVENTORY;
        }

        return ENTITY;
    }
}