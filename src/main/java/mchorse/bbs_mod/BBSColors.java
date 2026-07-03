package mchorse.bbs_mod;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * Theme-aware color palette for the BBS user interface.
 *
 * This class centralizes every derived UI color (surfaces, dividers, accent overlays, shadows)
 * along with the theme/brightness defaults they build on. The raw settings values themselves
 * (primary color, theme, background brightness) still live in {@link BBSSettings}; this class
 * only reads them to produce the concrete colors the interface renders with.
 */
public class BBSColors
{
	public static final int LIGHT_THEME = 0;
	public static final int DARK_THEME = 1;
	public static final int DEFAULT_THEME = DARK_THEME;

	public static final float DEFAULT_BACKGROUND_BRIGHTNESS = 1F;
	public static final float MIN_BACKGROUND_BRIGHTNESS = 0.5F;
	public static final float MAX_BACKGROUND_BRIGHTNESS = 1.5F;
	public static final int DEFAULT_PRIMARY_COLOR = 0x0088ff;
	/** Default secondary color: the (dark theme) lightest surface. The darker surfaces derive from it. */
	public static final int DEFAULT_SECONDARY_COLOR = 0x1d2127;

	private static final float IDENTITY_BRIGHTNESS = 1F;
	private static final float BRIGHTNESS_EPSILON = 0.001F;

	/* Dark-theme surfaces derive from the secondary color by darkening it (raised = secondary itself). */
	private static final float BASE_DARKEN = 0.79F;
	private static final float CHROME_DARKEN = 0.575F;
	private static final float DEEP_DARKEN = 0.5F;
	/* The divider is the one accent above the surfaces: the secondary color lifted toward white. */
	private static final float DIVIDER_LIGHTEN = 0.09F;

	private static final int LIGHT_CHROME_SURFACE = 0xffe6e9ef;
	private static final int LIGHT_BASE_SURFACE = 0xfff1f4f8;
	private static final int LIGHT_RAISED_SURFACE = 0xfff8fafd;
	private static final int LIGHT_DEEP_SURFACE = 0xffdee4ed;
	private static final int LIGHT_DIVIDER_COLOR = 0xffc2cbd8;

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

	public static boolean isLightTheme()
	{
		return BBSSettings.theme != null && BBSSettings.theme.get() == LIGHT_THEME;
	}

	private static int withAlpha(int color, int alpha)
	{
		return (color & Colors.RGB) | alpha;
	}

	private static float getBackgroundBrightnessFactor()
	{
		return BBSSettings.backgroundBrightness == null ? DEFAULT_BACKGROUND_BRIGHTNESS : BBSSettings.backgroundBrightness.get();
	}

	private static int applyBackgroundBrightness(int color)
	{
		float brightness = MathUtils.clamp(getBackgroundBrightnessFactor(), MIN_BACKGROUND_BRIGHTNESS, MAX_BACKGROUND_BRIGHTNESS);

		if (Math.abs(brightness - IDENTITY_BRIGHTNESS) < BRIGHTNESS_EPSILON)
		{
			return color;
		}

		int a = color & 0xff000000;
		int r = (color >> 16) & 0xff;
		int g = (color >> 8) & 0xff;
		int b = color & 0xff;

		if (brightness < 1F)
		{
			r = Math.round(r * brightness);
			g = Math.round(g * brightness);
			b = Math.round(b * brightness);
		}
		else
		{
			float factor = brightness - 1F;

			r += Math.round((255 - r) * factor);
			g += Math.round((255 - g) * factor);
			b += Math.round((255 - b) * factor);
		}

		r = MathUtils.clamp(r, 0, 255);
		g = MathUtils.clamp(g, 0, 255);
		b = MathUtils.clamp(b, 0, 255);

		return a | (r << 16) | (g << 8) | b;
	}

	private static int secondaryColor()
	{
		return BBSSettings.secondaryColor == null ? DEFAULT_SECONDARY_COLOR : BBSSettings.secondaryColor.get();
	}

	/**
	 * Resolve a background surface. In the light theme the fixed light color is used; in the dark
	 * theme the surface is DERIVED from the customizable secondary color by darkening it ({@code darken}
	 * = 1 is the secondary color itself, the lightest surface). Background brightness is applied on top.
	 */
	private static int getSurface(int lightColor, float darken)
	{
		int color;

		if (isLightTheme())
		{
			color = lightColor;
		}
		else
		{
			int secondary = secondaryColor();

			color = Colors.opaque(darken >= 1F ? secondary : Colors.mulRGB(secondary, darken));
		}

		return applyBackgroundBrightness(color);
	}

	public static int chromeSurface()
	{
		return getSurface(LIGHT_CHROME_SURFACE, CHROME_DARKEN);
	}

	public static int baseSurface()
	{
		return getSurface(LIGHT_BASE_SURFACE, BASE_DARKEN);
	}

	public static int raisedSurface()
	{
		return getSurface(LIGHT_RAISED_SURFACE, 1F);
	}

	public static int deepSurface()
	{
		return getSurface(LIGHT_DEEP_SURFACE, DEEP_DARKEN);
	}

	public static int dividerColor()
	{
		int color;

		if (isLightTheme())
		{
			color = LIGHT_DIVIDER_COLOR;
		}
		else
		{
			color = Colors.opaque(Colors.lerpRGB(secondaryColor(), Colors.WHITE, DIVIDER_LIGHTEN));
		}

		return applyBackgroundBrightness(color);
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
