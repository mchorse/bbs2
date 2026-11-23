package mchorse.bbs_mod;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.SettingsBuilder;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.core.ValueStringList;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.ui.ValueColors;
import mchorse.bbs_mod.settings.values.ui.ValueEditorLayout;
import mchorse.bbs_mod.settings.values.ui.ValueGizmoElements;
import mchorse.bbs_mod.settings.values.ui.ValueLanguage;
import mchorse.bbs_mod.settings.values.ui.ValueMotionPath;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.settings.values.ui.ValueSections;
import mchorse.bbs_mod.settings.values.ui.ValueStringKeys;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.KeyframeShape;

public class BBSSettings
{
	public static final String DEFAULT_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -vf %FILTERS% -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p %NAME%.mp4";
	public static final String DEFAULT_AUDIO_FFMPEG_ARGUMENTS = "-f rawvideo -pix_fmt bgr24 -s %WIDTH%x%HEIGHT% -r %FPS% -i - -i %AUDIO_TRACK% -vf %FILTERS% -c:v libx264 -preset ultrafast -tune zerolatency -qp 18 -pix_fmt yuv420p -c:a aac -b:a 128k -shortest %NAME%.mp4";

	public static ValueColors favoriteColors;
	public static ValueStringList textureFavorites;
	public static ValueStringKeys disabledMorphFormCategories;
	public static ValueSections sectionStates;
	public static ValueLanguage language;
	public static ValueInt primaryColor;
	public static ValueInt secondaryColor;
	public static ValueInt stencilHighlightColor;
	public static ValueBoolean hideTooltips;
	public static ValueBoolean hideShadows;
	public static ValueBoolean enableTrackpadIncrements;
	public static ValueBoolean enableTrackpadScrolling;
	public static ValueInt userIntefaceScale;
	public static ValueFloat fov;
	public static ValueBoolean forceQwerty;
	public static ValueBoolean freezeModels;
	public static ValueBoolean cacheFormThumbnails;
	public static ValueBoolean disableSmartCulling;
	public static ValueBoolean fixCoreShaderOpacity;
	public static ValueBoolean morphingFocusSearch;
	public static ValueFloat axesScale;
	public static ValueFloat axesThickness;
	public static ValueFloat planeSize;
	public static ValueBoolean axesKeepScreenSize;
	public static ValueFloat gizmoOpacity;
	public static ValueGizmoElements gizmoElements;
	public static ValueInt rotate3dSphereMode;
	public static ValueBoolean hideInactiveHandles;
	public static ValueFloat ikHandleSize;
	public static ValueFloat ikHandleOpacity;
	public static ValueFloat snapTranslate;
	public static ValueFloat snapRotate;
	public static ValueFloat snapScale;
	public static ValueBoolean uniformScale;
	public static ValueBoolean clickSound;
	public static ValueBoolean editorTabBar;
	public static ValueBoolean gizmos;
	public static ValueInt transformSpace;
	public static ValueBoolean poseMirrorEdit;
	public static ValueBoolean poseAlternateInvert;
	public static ValueBoolean poseShowDisabledBones;
	public static ValueFloat trackballSensitivity;
	public static ValueBoolean normalizeEulerInterpolation;

	public static ValueBoolean helpButton;
	public static ValueBoolean welcomeShown;
	public static ValueBoolean enableCursorRendering;
	public static ValueBoolean enableMouseButtonRendering;
	public static ValueBoolean enableKeystrokeRendering;
	public static ValueInt keystrokeOffset;
	public static ValueInt keystrokeMode;

	public static ValueLink backgroundImage;
	public static ValueInt backgroundColor;

	public static ValueBoolean chromaSkyEnabled;
	public static ValueInt chromaSkyColor;
	public static ValueBoolean chromaSkyTerrain;
	public static ValueFloat chromaSkyBillboard;

	public static ValueInt scrollbarWidth;
	public static ValueFloat scrollingSensitivity;
	public static ValueFloat scrollingSensitivityHorizontal;
	public static ValueBoolean scrollingSmoothness;
	public static ValueFloat scrollingSmoothnessIntensity;
	public static ValueBoolean scrollingDisableSmoothnessInEditors;

	public static ValueBoolean multiskinMultiThreaded;

	public static ValueString videoEncoderPath;
	public static ValueBoolean videoEncoderLog;
	public static ValueBoolean worldExportResizeWindow;
	public static ValueInt videoWidth;
	public static ValueInt videoHeight;
	public static ValueInt videoRenderScale;
	public static ValueInt videoFrameRate;
	public static ValueBoolean videoLimitFrameRate;
	public static ValueBoolean videoWaitChunks;
	public static ValueString videoExportPath;
	public static ValueBoolean videoExportAudio;
	public static ValueBoolean videoMuteAudioWhileRender;
	public static ValueInt videoMotionBlur;
	public static ValueInt videoHeldFrames;
	public static ValueInt videoShutter;
	public static ValueFloat videoDelay;
	public static ValueBoolean videoOpenFolderAfterExport;
	public static ValueBoolean videoPlaySoundAfterExport;
	public static ValueString videoArguments;
	public static ValueString videoArgumentsAudio;

	public static ValueFloat editorCameraSpeed;
	public static ValueFloat editorCameraAngleSpeed;
	public static ValueInt duration;
	public static ValueBoolean editorLoop;
	public static ValueBoolean anchorKeepTransform;
	public static ValueInt editorJump;
	public static ValueInt editorGuidesColor;
	public static ValueBoolean editorRuleOfThirds;
	public static ValueBoolean editorCenterLines;
	public static ValueBoolean editorCrosshair;
	public static ValueBoolean editorTimelineGrid;
	public static ValueInt editorPeriodicSave;
	public static ValueBoolean editorHorizontalFlight;
	public static ValueBoolean editorOrbitCenterMarker;
	public static ValueBoolean editorOrbitTeleportOnSwitch;
	public static ValueFloat editorCameraSmoothness;
	public static ValueBoolean editorPlayerFollowsCamera;
	public static ValueEditorLayout editorLayoutSettings;
	public static ValueOnionSkin editorOnionSkin;
	public static ValueMotionPath editorMotionPath;
	public static ValueBoolean editorSnapToMarkers;
	public static ValueBoolean editorClipPreview;
	public static ValueBoolean editorRewind;
	public static ValueBoolean editorMinutesBackup;
	public static ValueInt editorTrackWidth;
	public static ValueInt keyframeDefaultShape;
	public static ValueBoolean keyframeTooltip;
	public static ValueInt editorPreviewSizeMode;
	public static ValueInt editorPreviewCustomWidth;
	public static ValueInt editorPreviewCustomHeight;
	public static ValueFloat editorPreviewResolutionScale;

	public static ValueFloat recordingCountdown;
	public static ValueBoolean recordingSwipeDamage;
	public static ValueBoolean recordingOverlays;
	public static ValueBoolean recordingCameraPreview;

	public static ValueBoolean renderAllModelBlocks;
	public static ValueBoolean clickModelBlocks;

	public static ValueString entitySelectorsPropertyWhitelist;

	public static ValueBoolean damageControl;

	public static ValueBoolean shaderCurvesEnabled;
	public static ValueBoolean shaderCurvesAllFloats;

	public static ValueBoolean particlesDepthSorting;

	public static ValueBoolean audioWaveformVisibleInPreview;
	public static ValueBoolean audioWaveformVisibleInKeyframes;
	public static ValueInt audioWaveformDensity;
	public static ValueFloat audioWaveformWidth;
	public static ValueInt audioWaveformHeight;
	public static ValueBoolean audioWaveformFilename;
	public static ValueBoolean audioWaveformTime;
	public static ValueBoolean audioWaveformPreviewCombined;

	public static ValueString cdnUrl;
	public static ValueString cdnToken;

	public static int getDefaultDuration()
	{
		return duration == null ? 30 : duration.get();
	}

	/**
	 * Shared strength of smooth scrolling and timeline zoom. Zero means immediate movement.
	 */
	public static float getScrollSmoothingIntensity()
	{
		return scrollingSmoothness.get() ? scrollingSmoothnessIntensity.get() : 0F;
	}

	public static float getFov()
	{
		return BBSSettings.fov == null ? MathUtils.toRad(50) : MathUtils.toRad(BBSSettings.fov.get());
	}

	public static float getAxesDistanceScale(float distance)
	{
		return getAxesDistanceScale(distance, getFov());
	}

	public static float getAxesDistanceScale(float distance, float fov)
	{
		if (axesKeepScreenSize != null && axesKeepScreenSize.get())
		{
			float tanFov = (float) Math.tan(fov / 2.0);
			// 0.4663F is roughly tan(50 degrees / 2)
			float scale = (distance / 5F) * (tanFov / 0.4663F);

			return Math.max(scale, 0.0001F);
		}

		return 1F;
	}

	public static KeyframeShape getDefaultKeyframeShape()
	{
		if (keyframeDefaultShape == null)
		{
			return KeyframeShape.SQUARE;
		}

		int index = keyframeDefaultShape.get();
		KeyframeShape[] values = KeyframeShape.values();

		return index >= 0 && index < values.length ? values[index] : KeyframeShape.SQUARE;
	}

	public static void register(SettingsBuilder builder)
	{
		builder.category("appearance", Icons.LAYOUT);
		builder.register(language = new ValueLanguage("language"));
		enableTrackpadIncrements = builder.getBoolean("trackpad_increments", false);
		enableTrackpadScrolling = builder.getBoolean("trackpad_scrolling", false);
		userIntefaceScale = builder.getInt("ui_scale", 2, 0, 4);
		fov = builder.getFloat("fov", 40, 0, 180);
		forceQwerty = builder.getBoolean("force_qwerty", false);
		freezeModels = builder.getBoolean("freeze_models", true);
		cacheFormThumbnails = builder.getBoolean("cache_form_thumbnails", true);
		disableSmartCulling = builder.getBoolean("disable_smart_culling", false);
		fixCoreShaderOpacity = builder.getBoolean("fix_core_shader_opacity", false);
		morphingFocusSearch = builder.getBoolean("morphing_focus_search", false);
		uniformScale = builder.getBoolean("uniform_scale", false);
		clickSound = builder.getBoolean("click_sound", false);
		editorTabBar = builder.getBoolean("tab_bar", true);
		favoriteColors = new ValueColors("favorite_colors");
		builder.register(favoriteColors);
		textureFavorites = new ValueStringList("texture_favorites");
		textureFavorites.invisible();
		builder.register(textureFavorites);
		disabledMorphFormCategories = new ValueStringKeys("disabled_morph_form_categories");
		builder.register(disabledMorphFormCategories);
		keyframeTooltip = builder.getBoolean("keyframe_tooltip", true);

		builder.category("personalization", Icons.COLOR);
		primaryColor = builder.getInt("primary_color", BBSColors.DEFAULT_PRIMARY_COLOR).color();
		secondaryColor = builder.getInt("secondary_color", BBSColors.DEFAULT_SECONDARY_COLOR).color();
		stencilHighlightColor = builder.getInt("stencil_highlight_color", 0x2EFFFFFF).colorAlpha();
		editorTrackWidth = builder.getInt("track_width", 2, 1, 10);
		keyframeDefaultShape = builder.getInt("keyframe_default_shape", 0, 0, KeyframeShape.values().length - 1);
		hideTooltips = builder.getBoolean("hide_tooltips", false);
		hideShadows = builder.getBoolean("hide_shadows", false);

		builder.category("transformation", Icons.SCALE);
		gizmos = builder.getBoolean("gizmos", true);
		gizmoOpacity = builder.getFloat("gizmo_opacity", 1F, 0.1F, 1F);
		axesScale = builder.getFloat("axes_scale", 1.5F, 0F, 10F);
		axesThickness = builder.getFloat("axes_thickness", 0.6F, 0.25F, 3F);
		planeSize = builder.getFloat("plane_size", 1F, 0.1F, 3F);
		axesKeepScreenSize = builder.getBoolean("axes_keep_screen_size", true);
		gizmoElements = new ValueGizmoElements("gizmo_elements");
		builder.register(gizmoElements);
		rotate3dSphereMode = builder.getInt("rotate_3d_sphere_mode", 0);
		hideInactiveHandles = builder.getBoolean("hide_inactive_handles", true);
		ikHandleSize = builder.getFloat("ik_handle_size", 1F, 0.1F, 5F);
		ikHandleOpacity = builder.getFloat("ik_handle_opacity", 0.5F, 0.05F, 1F);
		snapTranslate = builder.getFloat("snap_translate", 1F, 0.001F, 100F);
		snapRotate = builder.getFloat("snap_rotate", 5F, 0.001F, 90F);
		snapScale = builder.getFloat("snap_scale", 0.1F, 0.001F, 10F);
		transformSpace = builder.getInt("space", 0, 0, 2);
		transformSpace.invisible();
		poseMirrorEdit = builder.getBoolean("pose_mirror_edit", false);
		poseMirrorEdit.invisible();
		poseAlternateInvert = builder.getBoolean("pose_alternate_invert", false);
		poseAlternateInvert.invisible();
		poseShowDisabledBones = builder.getBoolean("pose_show_disabled_bones", false);
		trackballSensitivity = builder.getFloat("trackball_sensitivity", 1F, 0.05F, 2F);
		normalizeEulerInterpolation = builder.getBoolean("normalize_euler_interpolation", false);

		builder.category("tutorials", Icons.HELP);
		helpButton = builder.getBoolean("help_button", true);
		welcomeShown = builder.getBoolean("welcome_shown", false);
		welcomeShown.invisible();
		enableCursorRendering = builder.getBoolean("cursor", false);
		enableMouseButtonRendering = builder.getBoolean("mouse_buttons", false);
		enableKeystrokeRendering = builder.getBoolean("keystrokes", false);
		keystrokeOffset = builder.getInt("keystrokes_offset", 10, 0, 20);
		keystrokeMode = builder.getInt("keystrokes_position", 1);

		builder.category("background", Icons.IMAGE);
		backgroundImage = builder.getRL("image", null);
		backgroundColor = builder.getInt("color", 0xff101217).colorAlpha();

		builder.category("chroma_sky", Icons.GLOBE);
		chromaSkyEnabled = builder.getBoolean("enabled", false);
		chromaSkyColor = builder.getInt("color", Colors.A75).color();
		chromaSkyTerrain = builder.getBoolean("terrain", true);
		chromaSkyBillboard = builder.getFloat("billboard", 0F, 0F, 256F);

		builder.category("scrollbars", Icons.VERTICAL);
		scrollbarWidth = builder.getInt("width", 4, 2, 10);
		scrollingSensitivity = builder.getFloat("sensitivity", 1F, 0F, 10F);
		scrollingSensitivityHorizontal = builder.getFloat("sensitivity_horizontal", 1F, 0F, 10F);
		scrollingSmoothness = builder.getBoolean("smoothness", true);
		scrollingSmoothnessIntensity = builder.getFloat("smoothness_intensity", 0.75F, 0F, 2F);
		scrollingDisableSmoothnessInEditors = builder.getBoolean("disable_smoothness_in_editors", false);

		builder.category("multiskin", Icons.USER);
		multiskinMultiThreaded = builder.getBoolean("multithreaded", true);

		builder.category("video", Icons.VIDEO_CAMERA);
		videoEncoderPath = builder.getString("encoder_path", "ffmpeg");
		videoEncoderLog = builder.getBoolean("log", true);
		worldExportResizeWindow = builder.getBoolean("world_export_resize_window", false);
		videoWidth = builder.getInt("width", 1280, 2, 8096);
		videoHeight = builder.getInt("height", 720, 2, 8096);
		videoRenderScale = builder.getInt("render_scale", 1, 1, 4);
		videoFrameRate = builder.getInt("frame_rate", 60, 10, 1000);
		videoLimitFrameRate = builder.getBoolean("limit_frame_rate", false);
		videoWaitChunks = builder.getBoolean("wait_chunks", true);
		videoExportPath = builder.getString("export_path", "");
		videoExportAudio = builder.getBoolean("audio", false);
		videoMuteAudioWhileRender = builder.getBoolean("mute_audio_while_render", false);
		videoMotionBlur = builder.getInt("motion_blur", 0, 0, 6);
		videoHeldFrames = builder.getInt("held_frames", 1, 1, 1000);
		videoShutter = builder.getInt("shutter", 0, 0, 360);
		videoDelay = builder.getFloat("delay", 0.5F, 0F, 30F);
		videoOpenFolderAfterExport = builder.getBoolean("open_folder_after_export", false);
		videoPlaySoundAfterExport = builder.getBoolean("play_sound_after_export", true);
		videoArguments = builder.getString("arguments", DEFAULT_FFMPEG_ARGUMENTS);
		videoArgumentsAudio = builder.getString("arguments_audio", DEFAULT_AUDIO_FFMPEG_ARGUMENTS);

		/* Camera editor */
		builder.category("editor", Icons.EDITOR);
		editorCameraSpeed = builder.getFloat("speed", 1F, 0.1F, 100F);
		editorCameraAngleSpeed = builder.getFloat("angle_speed", 1F, 0.1F, 100F);
		editorHorizontalFlight = builder.getBoolean("horizontal_flight", false);
		editorCameraSmoothness = builder.getFloat("camera_smoothness", 0.1F, 0F, 0.95F);
		editorPlayerFollowsCamera = builder.getBoolean("player_follows_camera", false);
		duration = builder.getInt("duration", 30, 1, 1000);
		editorSnapToMarkers = builder.getBoolean("snap_to_markers", false);
		editorClipPreview = builder.getBoolean("clip_preview", true);

		builder.category("film_editor", Icons.FILM);
		anchorKeepTransform = builder.getBoolean("anchor_keep_transform", true);
		editorJump = builder.getInt("jump", 5, 1, 1000);
		editorLoop = builder.getBoolean("loop", false);
		editorTimelineGrid = builder.getBoolean("timeline_grid", false);
		editorPeriodicSave = builder.getInt("periodic_save", 60, 0, 3600);
		editorMinutesBackup = builder.getBoolean("minutes_backup", true);
		builder.register(editorLayoutSettings = new ValueEditorLayout("editor_layout"));
		editorRewind = builder.getBoolean("rewind", true);
		editorOrbitCenterMarker = builder.getBoolean("orbit_center_marker", false);
		editorOrbitTeleportOnSwitch = builder.getBoolean("orbit_teleport_on_switch", true);

		builder.category("film_preview", Icons.LANDSCAPE);
		editorGuidesColor = builder.getInt("guides_color", 0xcccc0000).colorAlpha();
		editorRuleOfThirds = builder.getBoolean("rule_of_thirds", false);
		editorCenterLines = builder.getBoolean("center_lines", false);
		editorCrosshair = builder.getBoolean("crosshair", false);
		builder.register(editorOnionSkin = new ValueOnionSkin("onion_skin"));
		builder.register(editorMotionPath = new ValueMotionPath("motion_path"));
		editorPreviewSizeMode = builder.getInt("preview_size_mode", 0, 0, 2);
		editorPreviewCustomWidth = builder.getInt("preview_custom_width", 1280, 2, 16384);
		editorPreviewCustomHeight = builder.getInt("preview_custom_height", 720, 2, 16384);
		editorPreviewResolutionScale = builder.getFloat("preview_resolution_scale", 2F, 1F, 3F);

		builder.category("recording", Icons.SPHERE);
		recordingCountdown = builder.getFloat("countdown", 1.5F, 0F, 30F);
		recordingSwipeDamage = builder.getBoolean("swipe_damage", false);
		recordingOverlays = builder.getBoolean("overlays", true);
		recordingCameraPreview = builder.getBoolean("camera_preview", true);

		builder.category("model_blocks", Icons.BLOCK);
		renderAllModelBlocks = builder.getBoolean("render_all", true);
		clickModelBlocks = builder.getBoolean("click", true);

		builder.category("entity_selectors", Icons.POINTER);
		entitySelectorsPropertyWhitelist = builder.getString("whitelist", "CustomName,Name");

		builder.category("dc", Icons.EXCLAMATION);
		damageControl = builder.getBoolean("enabled", true);

		builder.category("shader_curves", Icons.CURVES);
		shaderCurvesEnabled = builder.getBoolean("enabled", true);
		shaderCurvesAllFloats = builder.getBoolean("all_floats", true);

		builder.category("particles", Icons.PARTICLE);
		particlesDepthSorting = builder.getBoolean("depth_sorting", false);

		builder.category("audio", Icons.SOUND);
		audioWaveformVisibleInPreview = builder.getBoolean("waveform_visible_preview", true);
		audioWaveformVisibleInKeyframes = builder.getBoolean("waveform_visible_keyframes", true);
		audioWaveformDensity = builder.getInt("waveform_density", 20, 10, 100);
		audioWaveformWidth = builder.getFloat("waveform_width", 0.8F, 0F, 1F);
		audioWaveformHeight = builder.getInt("waveform_height", 24, 10, 40);
		audioWaveformFilename = builder.getBoolean("waveform_filename", false);
		audioWaveformTime = builder.getBoolean("waveform_time", false);
		audioWaveformPreviewCombined = builder.getBoolean("waveform_preview_combined", false);

		builder.category("cdn", Icons.SERVER);
		cdnUrl = builder.getString("url", "");
		cdnToken = builder.getString("token", "");
	}

	public static void registerSections(SettingsBuilder builder)
	{
		builder.getSettings().invisible();

		builder.category("sections", Icons.LAYOUT);
		sectionStates = new ValueSections("states");
		builder.register(sectionStates);
	}

	/* Migration */

	public static boolean migrateLegacySettings(MapType root)
	{
		MapType appearance = root.getMap("appearance");
		MapType personalization = root.getMap("personalization");
		boolean migrated = false;

		migrated |= migrateLegacyValue(appearance, personalization, "primary_color");
		migrated |= migrateLegacyValue(appearance, personalization, "track_width");
		migrated |= migrateLegacyValue(appearance, personalization, "keyframe_default_shape");

		if (migrated)
		{
			root.put("personalization", personalization);
		}

		return migrated;
	}

	private static boolean migrateLegacyValue(MapType oldCategory, MapType newCategory, String key)
	{
		return migrateLegacyValue(oldCategory, newCategory, key, key);
	}

	private static boolean migrateLegacyValue(MapType oldCategory, MapType newCategory, String oldKey, String newKey)
	{
		if (newCategory.has(newKey) || !oldCategory.has(oldKey))
		{
			return false;
		}

		newCategory.put(newKey, oldCategory.get(oldKey).copy());

		return true;
	}
}
