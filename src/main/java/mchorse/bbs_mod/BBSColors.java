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
	public static final int DEFAULT_PRIMARY_COLOR = 0xff3242;

	private static final float IDENTITY_BRIGHTNESS = 1F;
	private static final float BRIGHTNESS_EPSILON = 0.001F;
	private static final int LIGHT_CHROME_SURFACE = 0xffe6e9ef;
	private static final int DARK_CHROME_SURFACE = 0xff111316;
	private static final int LIGHT_BASE_SURFACE = 0xfff1f4f8;
	private static final int DARK_BASE_SURFACE = 0xff171a1f;
	private static final int LIGHT_RAISED_SURFACE = 0xfff8fafd;
	private static final int DARK_RAISED_SURFACE = 0xff1d2127;
	private static final int LIGHT_DEEP_SURFACE = 0xffdee4ed;
	private static final int DARK_DEEP_SURFACE = 0xff0f1217;
	private static final int LIGHT_DIVIDER_COLOR = 0xffc2cbd8;
	private static final int DARK_DIVIDER_COLOR = 0xff30353d;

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

	private static int getThemeColor(int lightColor, int darkColor)
	{
		return isLightTheme() ? lightColor : darkColor;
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

	private static int getThemeSurface(int lightColor, int darkColor)
	{
		return applyBackgroundBrightness(getThemeColor(lightColor, darkColor));
	}

	public static int chromeSurface()
	{
		return getThemeSurface(LIGHT_CHROME_SURFACE, DARK_CHROME_SURFACE);
	}

	public static int baseSurface()
	{
		return getThemeSurface(LIGHT_BASE_SURFACE, DARK_BASE_SURFACE);
	}

	public static int raisedSurface()
	{
		return getThemeSurface(LIGHT_RAISED_SURFACE, DARK_RAISED_SURFACE);
	}

	public static int deepSurface()
	{
		return getThemeSurface(LIGHT_DEEP_SURFACE, DARK_DEEP_SURFACE);
	}

	public static int dividerColor()
	{
		return getThemeColor(LIGHT_DIVIDER_COLOR, DARK_DIVIDER_COLOR);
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
