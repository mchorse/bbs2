package mchorse.bbs_mod;

import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;

/**
 * Color palette for the BBS user interface.
 *
 * This class centralizes every derived UI color (surfaces, dividers, accent overlays, shadows)
 * along with the defaults they build on. The raw settings values themselves (primary color and
 * secondary color) still live in {@link BBSSettings}; this class only reads them to produce the
 * concrete colors the interface renders with.
 */
public class BBSColors
{
	public static final int DEFAULT_PRIMARY_COLOR = 0x0088ff;
	/** Default secondary color: the lightest surface. The darker surfaces derive from it. */
	public static final int DEFAULT_SECONDARY_COLOR = 0x1d2127;

	private static final float A0_DARKEN = 0F;
	private static final float A25_DARKEN = 0.25F;
	private static final float A50_DARKEN = 0.50F;
	private static final float A75_DARKEN = 0.75F;
	private static final float SHADE_HUE_SHIFT = 24F / 360F;
	private static final float SHADE_RAMP_FLOOR = 0.2F;
	private static final float SHADE_RAMP_CEIL = 0.4F;
	private static final float SHADE_FLOOR = 0.075F;
	private static final float SHADE_CEILING = 1F;

	/**
	 * Render-scoped: the film editor sets this so its inputs stay light on its dark panels.
	 */
	public static boolean lightInputs = false;

	public static int primaryColor()
	{
		return primaryColor(Colors.A50);
	}

	public static int primaryColor(int alpha)
	{
		return withAlpha(BBSSettings.primaryColor.get(), alpha);
	}

	private static int withAlpha(int color, int alpha)
	{
		return (color & Colors.RGB) | alpha;
	}

	private static int secondaryColor()
	{
		return BBSSettings.secondaryColor == null ? DEFAULT_SECONDARY_COLOR : BBSSettings.secondaryColor.get();
	}

	private static int getSurface(float factor)
	{
		int secondary = secondaryColor();

		Color rgb = new Color().set(secondary);
		Color hsv = Colors.RGBtoHSV(rgb.r, rgb.g, rgb.b);
		float ramp = Lerps.lerp(SHADE_RAMP_FLOOR, SHADE_RAMP_CEIL, hsv.b);

		float floor = hsv.b - 0.5F * ramp;
		float ceil = hsv.b + 0.5F * ramp;

		if (floor < SHADE_FLOOR)
		{
			ceil -= floor - SHADE_FLOOR;
			floor -= floor - SHADE_FLOOR;
		}
		else if (ceil > SHADE_CEILING)
		{
			floor -= ceil - SHADE_CEILING;
			ceil -= ceil - SHADE_CEILING;
		}

		float hue = hsv.r + SHADE_HUE_SHIFT * (factor - 0.5F);
		float saturation = hsv.g;
		float value = Lerps.lerp(floor, ceil, factor);

		hue -= (float) Math.floor(hue);

		return Colors.opaque(Colors.HSVtoRGB(hue, saturation, value).getARGBColor());
	}

	public static int a0()
	{
		return getSurface(A0_DARKEN);
	}

	public static int a25()
	{
		return getSurface(A25_DARKEN);
	}

	public static int a50()
	{
		return getSurface(A50_DARKEN);
	}

	public static int a75()
	{
		return getSurface(A75_DARKEN);
	}

	public static int a100()
	{
		return getSurface(1F);
	}

	public static int color(int color, int alpha)
	{
		return withAlpha(color, alpha);
	}

	public static int accentOverlay(int alpha)
	{
		return primaryColor(alpha);
	}

	public static int inputSurface()
	{
		return lightInputs ? a75() : a25();
	}

	public static int panelShadowOpaqueColor()
	{
		return Colors.A25 | BBSSettings.primaryColor.get();
	}

	public static int panelShadowTransparentColor()
	{
		return Colors.setA(BBSSettings.primaryColor.get(), 0F);
	}
}
