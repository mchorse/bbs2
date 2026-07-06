package mchorse.bbs_mod;

import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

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

	/* Surfaces derive from a100 (the secondary color) by scaling its brightness down in equal steps. */
	private static final float A75_DARKEN = 0.8F;
	private static final float A50_DARKEN = 0.65F;
	private static final float A25_DARKEN = 0.5F;
	/* As a surface darkens its shadow is pushed a touch cooler (hue) and richer (saturation) so the
	 * deep panels read as tinted shade rather than flat, muddy grey. Both scale with how dark it is. */
	private static final float SHADE_HUE_SHIFT = -36F / 360F;
	private static final float SHADE_SATURATION = 0.25F;
	/* a125 is the one accent above the surfaces: the secondary color lifted toward white. */
	private static final float A125_LIGHTEN = 0.18F;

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

	/**
	 * Resolve a background surface by DERIVING it from the customizable secondary color. {@code darken}
	 * = 1 returns the secondary color itself (the reference surface, {@link #a100()}); lower values
	 * darken it. Darkening isn't a flat multiply: the brightness (HSV value) scales by {@code darken},
	 * while the hue drifts cooler and the saturation rises in proportion to how dark the surface is.
	 */
	private static int getSurface(float darken)
	{
		int secondary = secondaryColor();

		if (darken >= 1F)
		{
			return Colors.opaque(secondary);
		}

		Color rgb = new Color().set(secondary);
		Color hsv = Colors.RGBtoHSV(rgb.r, rgb.g, rgb.b);
		float shade = 1F - darken;

		float hue = hsv.r + SHADE_HUE_SHIFT * shade;
		float saturation = Math.min(1F, hsv.g + SHADE_SATURATION * shade);
		float value = hsv.b * darken;

		hue -= (float) Math.floor(hue);

		return Colors.opaque(Colors.HSVtoRGB(hue, saturation, value).getARGBColor());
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

	public static int a125()
	{
		return Colors.opaque(Colors.lerpRGB(secondaryColor(), Colors.WHITE, A125_LIGHTEN));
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
		return lightInputs ? a100() : a25();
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
