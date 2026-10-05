package mchorse.bbs_mod.graphics.vertex;

import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormatElement;

public class VertexFormats
{
    private static final VertexFormatElement POSITION = DefaultVertexFormats.POSITION_3F;
    private static final VertexFormatElement COLOR = DefaultVertexFormats.COLOR_4UB;
    private static final VertexFormatElement TEXTURE = DefaultVertexFormats.TEX_2F;
    private static final VertexFormatElement OVERLAY = new VertexFormatElement(1, VertexFormatElement.EnumType.SHORT, VertexFormatElement.EnumUsage.UV, 2);
    private static final VertexFormatElement LIGHT = new VertexFormatElement(2, VertexFormatElement.EnumType.SHORT, VertexFormatElement.EnumUsage.UV, 2);
    private static final VertexFormatElement NORMAL = DefaultVertexFormats.NORMAL_3B;
    private static final VertexFormatElement PADDING = DefaultVertexFormats.PADDING_1B;

    public static final VertexFormat POSITION_COLOR = new VertexFormat(POSITION, COLOR);
    public static final VertexFormat POSITION_TEXTURE = new VertexFormat(POSITION, TEXTURE);
    public static final VertexFormat POSITION_TEXTURE_COLOR = new VertexFormat(POSITION, TEXTURE, COLOR);
    public static final VertexFormat POSITION_COLOR_TEXTURE = new VertexFormat(POSITION, COLOR, TEXTURE);
    public static final VertexFormat POSITION_TEXTURE_COLOR_LIGHT = new VertexFormat(POSITION, TEXTURE, COLOR, LIGHT);
    public static final VertexFormat POSITION_TEXTURE_LIGHT_COLOR = new VertexFormat(POSITION, TEXTURE, LIGHT, COLOR);
    public static final VertexFormat POSITION_COLOR_TEXTURE_LIGHT = new VertexFormat(POSITION, COLOR, TEXTURE, LIGHT);
    public static final VertexFormat POSITION_COLOR_TEXTURE_LIGHT_NORMAL = new VertexFormat(POSITION, COLOR, TEXTURE, LIGHT, NORMAL, PADDING);
    public static final VertexFormat POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL = new VertexFormat(POSITION, COLOR, TEXTURE, OVERLAY, LIGHT, NORMAL, PADDING);
}
