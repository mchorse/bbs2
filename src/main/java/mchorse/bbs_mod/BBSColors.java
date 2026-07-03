package mchorse.bbs_mod;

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

	/* Surfaces derive from the secondary color by darkening it (raised = secondary itself). */
	private static final float BASE_DARKEN = 0.79F;
	private static final float CHROME_DARKEN = 0.575F;
	private static final float DEEP_DARKEN = 0.5F;
	/* The divider is the one accent above the surfaces: the secondary color lifted toward white. */
	private static final float DIVIDER_LIGHTEN = 0.09F;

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
	 * Resolve a background surface by DERIVING it from the customizable secondary color: {@code darken}
	 * = 1 is the secondary color itself (the lightest surface), lower values darken it.
	 */
	private static int getSurface(float darken)
	{
		int secondary = secondaryColor();

		return Colors.opaque(darken >= 1F ? secondary : Colors.mulRGB(secondary, darken));
	}

	public static int chromeSurface()
	{
		return getSurface(CHROME_DARKEN);
	}

	public static int baseSurface()
	{
		return getSurface(BASE_DARKEN);
	}

	public static int raisedSurface()
	{
		return getSurface(1F);
	}

	public static int deepSurface()
	{
		return getSurface(DEEP_DARKEN);
	}

	public static int dividerColor()
	{
		return Colors.opaque(Colors.lerpRGB(secondaryColor(), Colors.WHITE, DIVIDER_LIGHTEN));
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
		return lightInputs ? raisedSurface() : deepSurface();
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
