package mchorse.bbs_mod.ui;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.graphics.window.BBSInput;

/**
 * IF THE KEYS DON'T APPEAR IN THE CONFIGURATION MENU, you used wrong constructor!
 * Use {@link KeyCombo#KeyCombo(String, IKey, int...)} intead of {@link KeyCombo#KeyCombo(IKey, int...)}!
 */
public class Keys
{
    /* General */
    public static final KeyCombo DESELECT = new KeyCombo("deselect", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_DESELECT, BBSInput.KEY_D, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo KEYBINDS = new KeyCombo("keybinds", UIKeys.KEYS_LIST, BBSInput.KEY_F9);
    public static final KeyCombo NEXT = new KeyCombo("next", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_NEXT, BBSInput.KEY_RIGHT).repeatable();
    public static final KeyCombo PLAUSE = new KeyCombo("plause", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE, BBSInput.KEY_SPACE);
    public static final KeyCombo PREV = new KeyCombo("prev", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PREV, BBSInput.KEY_LEFT).repeatable();
    public static final KeyCombo REDO = new KeyCombo("redo", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_REDO, BBSInput.KEY_Y, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo UNDO = new KeyCombo("undo", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_UNDO, BBSInput.KEY_Z, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo COPY = new KeyCombo("copy", UIKeys.GENERAL_COPY, BBSInput.KEY_C, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo CUT = new KeyCombo("cut", UIKeys.GENERAL_CUT, BBSInput.KEY_X, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo PASTE = new KeyCombo("paste", UIKeys.GENERAL_PASTE, BBSInput.KEY_V, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo PRESETS = new KeyCombo("presets", UIKeys.GENERAL_PRESETS, BBSInput.KEY_V, BBSInput.KEY_LEFT_SHIFT, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo SAVE = new KeyCombo("save", UIKeys.GENERAL_SAVE, BBSInput.KEY_S, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo DELETE = new KeyCombo("delete", UIKeys.GENERAL_REMOVE, BBSInput.KEY_DELETE);
    public static final KeyCombo CONFIRM = new KeyCombo("confirm", UIKeys.GENERAL_CONFIRM, BBSInput.KEY_ENTER, BBSInput.KEY_LEFT_CONTROL);
    public static final KeyCombo CLOSE = new KeyCombo("close", UIKeys.GENERAL_CLOSE, BBSInput.KEY_ESCAPE);

    /* Camera editor */
    public static final KeyCombo ADD_AT_CURSOR = new KeyCombo("add_at_cursor", UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_CURSOR, BBSInput.KEY_A, BBSInput.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo ADD_AT_TICK = new KeyCombo("add_at_tick", UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_TICK, BBSInput.KEY_A, BBSInput.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo ADD_ON_TOP = new KeyCombo("add_on_top", UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_ON_TOP, BBSInput.KEY_A, BBSInput.KEY_LEFT_SHIFT, BBSInput.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo ADD_MARKER = new KeyCombo("add_marker", UIKeys.FILM_MARKER_ADD, BBSInput.KEY_G, BBSInput.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo CLIP_CUT = new KeyCombo("clip_cut", UIKeys.CAMERA_TIMELINE_CONTEXT_CUT, BBSInput.KEY_C, BBSInput.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo CLIP_DURATION = new KeyCombo("clip_duration", UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT_DURATION, BBSInput.KEY_M).categoryKey("camera");
    public static final KeyCombo CLIP_ENABLE = new KeyCombo("clip_enable", UIKeys.CAMERA_TIMELINE_KEYS_ENABLED, BBSInput.KEY_J).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_ALL = new KeyCombo("clip_select_all", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_ALL, BBSInput.KEY_A, BBSInput.KEY_LEFT_CONTROL).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_TRACK = new KeyCombo("clip_select_track", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_TRACK, BBSInput.KEY_A, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_TRACK_BEFORE = new KeyCombo("clip_select_track_before", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_TRACK_BEFORE, BBSInput.KEY_COMMA, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_TRACK_AFTER = new KeyCombo("clip_select_track_after", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_TRACK_AFTER, BBSInput.KEY_PERIOD, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SCALE_TIME = new KeyCombo("clip_scale_time", UIKeys.KEYFRAMES_KEYS_SCALE_TIME, BBSInput.KEY_V).categoryKey("camera");
    public static final KeyCombo CLIP_SHIFT = new KeyCombo("clip_shift", UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT, BBSInput.KEY_S, BBSInput.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_AFTER = new KeyCombo("clip_select_after", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_SELECT_AFTER, BBSInput.KEY_PERIOD, BBSInput.KEY_LEFT_CONTROL).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_BEFORE = new KeyCombo("clip_select_before", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_SELECT_BEFORE, BBSInput.KEY_COMMA, BBSInput.KEY_LEFT_CONTROL).categoryKey("camera");
    public static final KeyCombo FLIGHT = new KeyCombo("flight", UIKeys.CAMERA_EDITOR_KEYS_MODES_FLIGHT, BBSInput.KEY_F).categoryKey("camera");
    public static final KeyCombo LOOPING = new KeyCombo("looping", UIKeys.CAMERA_EDITOR_KEYS_MODES_LOOPING, BBSInput.KEY_L).categoryKey("camera");
    public static final KeyCombo LOOPING_SET_MAX = new KeyCombo("looping_set_max", UIKeys.CAMERA_EDITOR_KEYS_LOOPING_SET_MAX, BBSInput.KEY_RIGHT_BRACKET).categoryKey("camera");
    public static final KeyCombo LOOPING_SET_MIN = new KeyCombo("looping_set_min", UIKeys.CAMERA_EDITOR_KEYS_LOOPING_SET_MIN, BBSInput.KEY_LEFT_BRACKET).categoryKey("camera");
    public static final KeyCombo NEXT_CLIP = new KeyCombo("next_clip", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_NEXT_CLIP, BBSInput.KEY_RIGHT, BBSInput.KEY_LEFT_SHIFT).repeatable().categoryKey("camera");
    public static final KeyCombo PREV_CLIP = new KeyCombo("prev_clip", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PREV_CLIP, BBSInput.KEY_LEFT, BBSInput.KEY_LEFT_SHIFT).repeatable().categoryKey("camera");
    public static final KeyCombo JUMP_FORWARD = new KeyCombo("jump_forward", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_JUMP_FORWARD, BBSInput.KEY_UP).repeatable().categoryKey("camera");
    public static final KeyCombo JUMP_BACKWARD = new KeyCombo("jump_backward", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_JUMP_BACKWARD, BBSInput.KEY_DOWN).repeatable().categoryKey("camera");
    public static final KeyCombo FADE_IN = new KeyCombo("fade_in", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FADE_IN, BBSInput.KEY_COMMA).categoryKey("camera");
    public static final KeyCombo FADE_OUT = new KeyCombo("fade_out", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FADE_OUT, BBSInput.KEY_PERIOD).categoryKey("camera");

    /* Flight mode keybinds */
    public static final KeyCombo FLIGHT_FORWARD = new KeyCombo("flight_forward", UIKeys.CAMERA_FLIGHT_FLIGHT_FORWARD, BBSInput.KEY_W).categoryKey("flight");
    public static final KeyCombo FLIGHT_BACKWARD = new KeyCombo("flight_backward", UIKeys.CAMERA_FLIGHT_FLIGHT_BACKWARD, BBSInput.KEY_S).categoryKey("flight");
    public static final KeyCombo FLIGHT_LEFT = new KeyCombo("flight_left", UIKeys.CAMERA_FLIGHT_FLIGHT_LEFT, BBSInput.KEY_A).categoryKey("flight");
    public static final KeyCombo FLIGHT_RIGHT = new KeyCombo("flight_right", UIKeys.CAMERA_FLIGHT_FLIGHT_RIGHT, BBSInput.KEY_D).categoryKey("flight");
    public static final KeyCombo FLIGHT_UP = new KeyCombo("flight_up", UIKeys.CAMERA_FLIGHT_FLIGHT_UP, BBSInput.KEY_SPACE).categoryKey("flight");
    public static final KeyCombo FLIGHT_DOWN = new KeyCombo("flight_down", UIKeys.CAMERA_FLIGHT_FLIGHT_DOWN, BBSInput.KEY_LEFT_SHIFT).categoryKey("flight");
    public static final KeyCombo FLIGHT_TILT_UP = new KeyCombo("flight_tilt_up", UIKeys.CAMERA_FLIGHT_FLIGHT_TILT_UP, BBSInput.KEY_UP).categoryKey("flight");
    public static final KeyCombo FLIGHT_TILT_DOWN = new KeyCombo("flight_tilt_down", UIKeys.CAMERA_FLIGHT_FLIGHT_TILT_DOWN, BBSInput.KEY_DOWN).categoryKey("flight");
    public static final KeyCombo FLIGHT_PAN_LEFT = new KeyCombo("flight_pan_left", UIKeys.CAMERA_FLIGHT_FLIGHT_PAN_LEFT, BBSInput.KEY_LEFT).categoryKey("flight");
    public static final KeyCombo FLIGHT_PAN_RIGHT = new KeyCombo("flight_pan_right", UIKeys.CAMERA_FLIGHT_FLIGHT_PAN_RIGHT, BBSInput.KEY_RIGHT).categoryKey("flight");

    /* Dashboard */
    public static final KeyCombo CYCLE_PANELS = new KeyCombo("cycle_panels", UIKeys.DASHBOARD_KEYS_CYCLE_PANELS, BBSInput.KEY_TAB).categoryKey("dashboard");
    public static final KeyCombo OPEN_DATA_MANAGER = new KeyCombo("data_manager", UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER, BBSInput.KEY_N).categoryKey("dashboard");
    public static final KeyCombo OPEN_NEW_TAB = new KeyCombo("new_tab", UIKeys.PANELS_KEYS_OPEN_NEW_TAB, BBSInput.KEY_N, BBSInput.KEY_LEFT_CONTROL).categoryKey("dashboard");
    public static final KeyCombo OPEN_UTILITY_PANEL = new KeyCombo("utility_panel", UIKeys.UTILITY_TITLE, BBSInput.KEY_F6).categoryKey("dashboard");
    public static final KeyCombo TOGGLE_DEBUG = new KeyCombo("toggle_debug", UIKeys.DASHBOARD_KEYS_TOGGLE_DEBUG, BBSInput.KEY_F5).categoryKey("dashboard");
    public static final KeyCombo TOGGLE_VISIBILITY = new KeyCombo("toggle", UIKeys.DASHBOARD_CONTEXT_TOGGLE_VISIBILITY, BBSInput.KEY_F1).categoryKey("dashboard");

    /* Audio editor */
    public static final KeyCombo AUDIO_GAIN = new KeyCombo("audio_gain", UIKeys.AUDIO_CONTEXT_GAIN, BBSInput.KEY_G, BBSInput.KEY_LEFT_CONTROL).categoryKey("audio");
    public static final KeyCombo AUDIO_FADE_IN = new KeyCombo("audio_fade_in", UIKeys.AUDIO_CONTEXT_FADE_IN, BBSInput.KEY_F, BBSInput.KEY_LEFT_CONTROL).categoryKey("audio");
    public static final KeyCombo AUDIO_FADE_OUT = new KeyCombo("audio_fade_out", UIKeys.AUDIO_CONTEXT_FADE_OUT, BBSInput.KEY_F, BBSInput.KEY_LEFT_SHIFT, BBSInput.KEY_LEFT_CONTROL).categoryKey("audio");

    /* Forms */
    public static final KeyCombo FORMS_FOCUS = new KeyCombo("focus", UIKeys.FORMS_LIST_CONTEXT_FOCUS, BBSInput.KEY_F, BBSInput.KEY_LEFT_CONTROL).categoryKey("forms");
    public static final KeyCombo FORMS_PICK = new KeyCombo("pick", UIKeys.GENERAL_PICK, BBSInput.KEY_P).categoryKey("forms");
    public static final KeyCombo FORMS_EDIT = new KeyCombo("edit", UIKeys.GENERAL_EDIT, BBSInput.KEY_E).categoryKey("forms");
    public static final KeyCombo FORMS_PICK_ALT = new KeyCombo("pick_alt", UIKeys.GENERAL_PICK, BBSInput.KEY_P, BBSInput.KEY_LEFT_SHIFT).categoryKey("forms");
    public static final KeyCombo FORMS_EDIT_ALT = new KeyCombo("edit_alt", UIKeys.GENERAL_EDIT, BBSInput.KEY_E, BBSInput.KEY_LEFT_SHIFT).categoryKey("forms");
    public static final KeyCombo FORMS_PICK_TEXTURE = new KeyCombo("pick_texture", UIKeys.FORMS_EDITOR_MODEL_PICK_TEXTURE, BBSInput.KEY_P, BBSInput.KEY_LEFT_SHIFT).categoryKey("forms");
    public static final KeyCombo FORMS_OPEN_STATES_EDITOR = new KeyCombo("open_states_editor", UIKeys.FORMS_EDITOR_STATES_OPEN, BBSInput.KEY_BACKSLASH).categoryKey("forms");
    public static final KeyCombo FORMS_TOGGLE_BODY_PART_GIZMO = new KeyCombo("toggle_body_part_gizmo", UIKeys.FORMS_EDITOR_BODY_PART_GIZMO, BBSInput.KEY_Q, BBSInput.KEY_LEFT_CONTROL).categoryKey("forms");

    /* Pixel editor */
    public static final KeyCombo PIXEL_ALPHA_LOCK = new KeyCombo("alpha_lock", UIKeys.TEXTURES_ALPHA_LOCK, BBSInput.KEY_T).categoryKey("pixels");
    public static final KeyCombo PIXEL_MIRROR = new KeyCombo("mirror", UIKeys.TEXTURES_MODEL_MIRROR, BBSInput.KEY_F, BBSInput.KEY_LEFT_SHIFT).categoryKey("pixels");
    public static final KeyCombo PIXEL_SWAP = new KeyCombo("swap", UIKeys.TEXTURES_KEYS_SWAP, BBSInput.KEY_X).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_BRUSH = new KeyCombo("tool_brush", UIKeys.TEXTURES_KEYS_TOOL_BRUSH, BBSInput.KEY_B).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_ERASER = new KeyCombo("tool_eraser", UIKeys.TEXTURES_KEYS_TOOL_ERASER, BBSInput.KEY_E).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_MOVE = new KeyCombo("tool_move", UIKeys.TEXTURES_KEYS_TOOL_MOVE, BBSInput.KEY_V).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_FILL = new KeyCombo("tool_fill", UIKeys.TEXTURES_KEYS_TOOL_FILL, BBSInput.KEY_F).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_GRADIENT = new KeyCombo("tool_gradient", UIKeys.TEXTURES_KEYS_TOOL_GRADIENT, BBSInput.KEY_G).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_SELECTION = new KeyCombo("tool_selection", UIKeys.TEXTURES_TOOLS_SELECTION, BBSInput.KEY_M).categoryKey("pixels");
    public static final KeyCombo PIXEL_DESELECT = new KeyCombo("deselect", UIKeys.TEXTURES_DESELECT, BBSInput.KEY_D, BBSInput.KEY_LEFT_CONTROL).categoryKey("pixels");
    public static final KeyCombo PIXEL_INVERT_SELECTION = new KeyCombo("invert_selection", UIKeys.TEXTURES_SELECTION_INVERT, BBSInput.KEY_I, BBSInput.KEY_LEFT_CONTROL).categoryKey("pixels");
    public static final KeyCombo PIXEL_COPY_HEX = new KeyCombo("copy_hex", UIKeys.TEXTURES_VIEWER_CONTEXT_COPY_HEX, BBSInput.KEY_C, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("pixels");
    public static final KeyCombo PIXEL_BRUSH_DEC = new KeyCombo("brush_dec", UIKeys.TEXTURES_KEYS_BRUSH_DEC, BBSInput.KEY_LEFT_BRACKET).repeatable().categoryKey("pixels");
    public static final KeyCombo PIXEL_BRUSH_INC = new KeyCombo("brush_inc", UIKeys.TEXTURES_KEYS_BRUSH_INC, BBSInput.KEY_RIGHT_BRACKET).repeatable().categoryKey("pixels");
    public static final KeyCombo PIXEL_VIEW_ALL = new KeyCombo("view_all", UIKeys.TEXTURES_KEYS_VIEW_ALL, BBSInput.KEY_HOME).categoryKey("pixels");
    public static final KeyCombo PIXEL_MODEL_HIDE = new KeyCombo("model_hide", UIKeys.TEXTURES_KEYS_MODEL_HIDE, -BBSInput.MOUSE_BUTTON_4).categoryKey("pixels");
    public static final KeyCombo PIXEL_MODEL_ISOLATE = new KeyCombo("model_isolate", UIKeys.TEXTURES_KEYS_MODEL_ISOLATE, -BBSInput.MOUSE_BUTTON_5).categoryKey("pixels");
    public static final KeyCombo PIXEL_MODEL_SHOW_ALL = new KeyCombo("model_show_all", UIKeys.TEXTURES_MODEL_SHOW_ALL, BBSInput.KEY_H, BBSInput.KEY_LEFT_ALT).categoryKey("pixels");

    /* Keyframes */
    public static final KeyCombo KEYFRAMES_MAXIMIZE = new KeyCombo("maximize", UIKeys.KEYFRAMES_CONTEXT_MAXIMIZE, BBSInput.KEY_HOME).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_ALL = new KeyCombo("select_all", UIKeys.KEYFRAMES_CONTEXT_SELECT_ALL, BBSInput.KEY_A, BBSInput.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_DESELECT = new KeyCombo("deselect", UIKeys.KEYFRAMES_KEYS_DESELECT, BBSInput.KEY_D, BBSInput.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_TRACK = new KeyCombo("select_track", UIKeys.KEYFRAMES_KEYS_SELECT_TRACK, BBSInput.KEY_A, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_TRACK_LEFT = new KeyCombo("select_track_left", UIKeys.KEYFRAMES_KEYS_SELECT_TRACK_LEFT, BBSInput.KEY_COMMA, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_TRACK_RIGHT = new KeyCombo("select_track_right", UIKeys.KEYFRAMES_KEYS_SELECT_TRACK_RIGHT, BBSInput.KEY_PERIOD, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_INTERP = new KeyCombo("interp", UIKeys.KEYFRAMES_KEYS_TOGGLE_INTERP, BBSInput.KEY_T, BBSInput.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_MOTION_SHIFT = new KeyCombo("motion_shift", UIKeys.KEYFRAMES_KEYS_TOGGLE_MOTION_SHIFT, BBSInput.KEY_V, BBSInput.KEY_LEFT_ALT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_LEFT = new KeyCombo("select_left", UIKeys.KEYFRAMES_KEYS_SELECT_LEFT, BBSInput.KEY_COMMA, BBSInput.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_RIGHT = new KeyCombo("select_right", UIKeys.KEYFRAMES_KEYS_SELECT_RIGHT, BBSInput.KEY_PERIOD, BBSInput.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_SAME = new KeyCombo("select_same", UIKeys.KEYFRAMES_KEYS_SELECT_SAME, BBSInput.KEY_L).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SCALE_TIME = new KeyCombo("scale_time", UIKeys.KEYFRAMES_KEYS_SCALE_TIME, BBSInput.KEY_V).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_STACK_KEYFRAMES = new KeyCombo("stack_keyframes", UIKeys.KEYFRAMES_KEYS_STACK_KEYFRAMES, BBSInput.KEY_B).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_PREV = new KeyCombo("select_prev", UIKeys.KEYFRAMES_KEYS_SELECT_PREV, BBSInput.KEY_LEFT_BRACKET).repeatable().categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_NEXT = new KeyCombo("select_next", UIKeys.KEYFRAMES_KEYS_SELECT_NEXT, BBSInput.KEY_RIGHT_BRACKET).repeatable().categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SPREAD = new KeyCombo("spread", UIKeys.KEYFRAMES_CONTEXT_SPREAD, BBSInput.KEY_B, BBSInput.KEY_LEFT_ALT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_ADJUST_VALUES = new KeyCombo("adjust_values", UIKeys.KEYFRAMES_CONTEXT_ADJUST_VALUES, BBSInput.KEY_N, BBSInput.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_FLIP = new KeyCombo("flip", UIKeys.KEYFRAMES_CONTEXT_FLIP, BBSInput.KEY_F, BBSInput.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SHIFT = new KeyCombo("shift", UIKeys.KEYFRAMES_KEYS_SHIFT, BBSInput.KEY_S, BBSInput.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_ADD_KEYFRAME = new KeyCombo("add_keyframe", UIKeys.FILM_ADD_KEYFRAME, BBSInput.KEY_A, BBSInput.KEY_LEFT_ALT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_ADD_KEYFRAME_COLUMN = new KeyCombo("add_keyframe_column", UIKeys.FILM_ADD_KEYFRAME_COLUMN, BBSInput.KEY_A, BBSInput.KEY_LEFT_ALT, BBSInput.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_FLIP_POSE = new KeyCombo("flip_pose", UIKeys.FILM_FLIP_POSE_KEYFRAMES, BBSInput.KEY_F, BBSInput.KEY_LEFT_SHIFT, BBSInput.KEY_LEFT_CONTROL).categoryKey("keyframes");

    /* Transformations */
    public static final KeyCombo TRANSFORMATIONS_TRANSLATE = new KeyCombo("translate", UIKeys.TRANSFORMS_TRANSLATE, BBSInput.KEY_G).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_SCALE = new KeyCombo("scale", UIKeys.TRANSFORMS_SCALE, BBSInput.KEY_S).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_ROTATE = new KeyCombo("rotate", UIKeys.TRANSFORMS_ROTATE, BBSInput.KEY_R).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_X = new KeyCombo("x", UIKeys.GENERAL_X, BBSInput.KEY_X).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_Y = new KeyCombo("y", UIKeys.GENERAL_Y, BBSInput.KEY_Y).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_Z = new KeyCombo("z", UIKeys.GENERAL_Z, BBSInput.KEY_Z).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_TOGGLE_AXES = new KeyCombo("toggle_axes", UIKeys.TRANSFORMS_KEYS_TOGGLE_AXES, BBSInput.KEY_F8).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_HIDE_GIZMO = new KeyCombo("hide_gizmo", UIKeys.TRANSFORMS_KEYS_HIDE_GIZMO, BBSInput.KEY_LEFT_ALT).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_TOGGLE_SPACE = new KeyCombo("toggle_space", UIKeys.TRANSFORMS_KEYS_TOGGLE_SPACE, BBSInput.KEY_Q).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_TOGGLE_FIX = new KeyCombo("toggle_fix", UIKeys.TRANSFORMS_KEYS_TOGGLE_FIX, BBSInput.KEY_Y).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_MIRROR_EDIT = new KeyCombo("mirror_edit", UIKeys.TRANSFORMS_KEYS_MIRROR_EDIT, BBSInput.KEY_F, BBSInput.KEY_LEFT_SHIFT).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_RESET = new KeyCombo("reset", UIKeys.TRANSFORMS_CONTEXT_RESET, BBSInput.KEY_R, BBSInput.KEY_LEFT_SHIFT).categoryKey("transformations");

    /* Film controller */
    public static final KeyCombo FILM_CONTROLLER_START_RECORDING = new KeyCombo("start_recording", UIKeys.FILM_CONTROLLER_KEYS_START_RECORDING, BBSInput.KEY_R, BBSInput.KEY_LEFT_CONTROL).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_INSERT_FRAME = new KeyCombo("insert_frame", UIKeys.FILM_CONTROLLER_KEYS_INSERT_FRAME, BBSInput.KEY_I).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_CONTROL = new KeyCombo("toggle_control", UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL, BBSInput.KEY_H).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_ORBIT_MODE = new KeyCombo("toggle_orbit_mode", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE, BBSInput.KEY_F3).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TELEPORT_ORBIT = new KeyCombo("teleport_orbit_record", UIKeys.FILM_CONTROLLER_KEYS_TELEPORT_ORBIT, BBSInput.KEY_C).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ATTACH_ORBIT = new KeyCombo("attach_orbit_record", UIKeys.FILM_CONTROLLER_KEYS_ATTACH_ORBIT, BBSInput.KEY_Z, BBSInput.KEY_LEFT_SHIFT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_MOVE_REPLAY_TO_CURSOR = new KeyCombo("move_replay_to_cursor", UIKeys.FILM_CONTROLLER_KEYS_MOVE_REPLAY_TO_CURSOR, BBSInput.KEY_G, BBSInput.KEY_LEFT_CONTROL).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_RESTART_ACTIONS = new KeyCombo("restart_actions", UIKeys.FILM_CONTROLLER_KEYS_RESTART_ACTIONS, BBSInput.KEY_R, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_ONION_SKIN = new KeyCombo("toggle_onion_skin", UIKeys.FILM_CONTROLLER_ONION_SKIN_KEYS_TOGGLE, BBSInput.KEY_O).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_MOTION_PATH = new KeyCombo("toggle_motion_path", UIKeys.FILM_CONTROLLER_MOTION_PATH_KEYS_TOGGLE, BBSInput.KEY_M, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_MOTION_PATH_PIN = new KeyCombo("toggle_motion_path_pin", UIKeys.FILM_CONTROLLER_MOTION_PATH_KEYS_TOGGLE_PIN, BBSInput.KEY_M, BBSInput.KEY_LEFT_ALT, BBSInput.KEY_LEFT_SHIFT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_AUTO_KEY = new KeyCombo("toggle_auto_key", UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_AUTO_KEY, BBSInput.KEY_T).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_MULTI_EDIT = new KeyCombo("toggle_multi_edit", UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_MULTI_EDIT, BBSInput.KEY_T, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CYCLE_EDITORS = new KeyCombo("cycle_editors", UIKeys.FILM_CONTROLLER_KEYS_CYCLE_EDITORS, BBSInput.KEY_GRAVE_ACCENT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CYCLE_TABS = new KeyCombo("cycle_tabs", UIKeys.FILM_CONTROLLER_KEYS_CYCLE_TABS, BBSInput.KEY_TAB, BBSInput.KEY_LEFT_CONTROL).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_PREV_REPLAY = new KeyCombo("prev_replay", UIKeys.FILM_CONTROLLER_KEYS_PREV_REPLAY, BBSInput.KEY_PAGE_UP).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_NEXT_REPLAY = new KeyCombo("next_replay", UIKeys.FILM_CONTROLLER_KEYS_NEXT_REPLAY, BBSInput.KEY_PAGE_DOWN).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_CAMERA = new KeyCombo("camera_mode_camera", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_CAMERA), BBSInput.KEY_1).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_ORBIT = new KeyCombo("camera_mode_orbit", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_ORBIT), BBSInput.KEY_2).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_FIRST_PERSON = new KeyCombo("camera_mode_first_person", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_FIRST_PERSON), BBSInput.KEY_3).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_THIRD_PERSON_BACK = new KeyCombo("camera_mode_third_person_back", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_BACK), BBSInput.KEY_4).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_THIRD_PERSON_FRONT = new KeyCombo("camera_mode_third_person_front", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_FRONT), BBSInput.KEY_5).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_FRONT = new KeyCombo("orbit_view_front", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_FRONT), BBSInput.KEY_1, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_BACK = new KeyCombo("orbit_view_back", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_BACK), BBSInput.KEY_2, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_LEFT = new KeyCombo("orbit_view_left", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_LEFT), BBSInput.KEY_3, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_RIGHT = new KeyCombo("orbit_view_right", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_RIGHT), BBSInput.KEY_4, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_TOP = new KeyCombo("orbit_view_top", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_TOP), BBSInput.KEY_5, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_BOTTOM = new KeyCombo("orbit_view_bottom", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_BOTTOM), BBSInput.KEY_6, BBSInput.KEY_LEFT_ALT).categoryKey("film_controller");

    /* Replays editor */
    public static final KeyCombo REPLAYS_DUPE = new KeyCombo("replays_dupe", UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, BBSInput.KEY_D, BBSInput.KEY_LEFT_CONTROL).categoryKey("replays_editor");
    public static final KeyCombo REPLAYS_SELECT_ALL = new KeyCombo("replays_select_all", UIKeys.KEYFRAMES_CONTEXT_SELECT_ALL, BBSInput.KEY_A, BBSInput.KEY_LEFT_CONTROL).categoryKey("replays_editor");

    /* Animation layers (film replay dope sheet) */
    public static final KeyCombo FILM_LAYER_BASE = new KeyCombo("film_layer_base", UIKeys.FILM_LAYERS_SELECT_BASE, BBSInput.KEY_1, BBSInput.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_1 = new KeyCombo("film_layer_1", UIKeys.FILM_LAYERS_SELECT_1, BBSInput.KEY_2, BBSInput.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_2 = new KeyCombo("film_layer_2", UIKeys.FILM_LAYERS_SELECT_2, BBSInput.KEY_3, BBSInput.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_3 = new KeyCombo("film_layer_3", UIKeys.FILM_LAYERS_SELECT_3, BBSInput.KEY_4, BBSInput.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_4 = new KeyCombo("film_layer_4", UIKeys.FILM_LAYERS_SELECT_4, BBSInput.KEY_5, BBSInput.KEY_LEFT_SHIFT).categoryKey("animation_layers");

    /* Recording groups */
    public static final KeyCombo RECORDING_GROUP_ALL = new KeyCombo("all", UIKeys.FILM_GROUPS_ALL, BBSInput.KEY_1).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_LEFT_STICK = new KeyCombo("left_stick", UIKeys.FILM_GROUPS_LEFT_STICK, BBSInput.KEY_2).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_RIGHT_STICK = new KeyCombo("right_stick", UIKeys.FILM_GROUPS_RIGHT_STICK, BBSInput.KEY_3).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_TRIGGERS = new KeyCombo("triggers", UIKeys.FILM_GROUPS_TRIGGERS, BBSInput.KEY_4).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_EXTRA_1 = new KeyCombo("extra_1", UIKeys.FILM_GROUPS_EXTRA_1, BBSInput.KEY_5).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_EXTRA_2 = new KeyCombo("extra_2", UIKeys.FILM_GROUPS_EXTRA_2, BBSInput.KEY_6).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_ONLY_POSITION = new KeyCombo("only_position", UIKeys.FILM_GROUPS_ONLY_POSITION, BBSInput.KEY_7).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_ONLY_ROTATION = new KeyCombo("only_rotation", UIKeys.FILM_GROUPS_ONLY_ROTATION, BBSInput.KEY_8).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_POS_ROT = new KeyCombo("pos_rot", UIKeys.FILM_GROUPS_ONLY_POS_ROT, BBSInput.KEY_9).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_OUTSIDE = new KeyCombo("outside", UIKeys.FILM_GROUPS_OUTSIDE, BBSInput.KEY_R).categoryKey("recording_groups");

    /* Model block editor */
    public static final KeyCombo MODEL_BLOCKS_MOVE_TO = new KeyCombo("move_to", UIKeys.MODEL_BLOCKS_KEYS_MOVE_TO, BBSInput.KEY_G, BBSInput.KEY_LEFT_CONTROL).categoryKey("model_blocks");
    public static final KeyCombo MODEL_BLOCKS_TOGGLE_RENDERING = new KeyCombo("toggle_rendering", UIKeys.MODEL_BLOCKS_KEYS_TOGGLE_RENDERING, BBSInput.KEY_F7).categoryKey("model_blocks");
    public static final KeyCombo MODEL_BLOCKS_TELEPORT = new KeyCombo("teleport", UIKeys.MODEL_BLOCKS_KEYS_TELEPORT, BBSInput.KEY_T, BBSInput.KEY_LEFT_CONTROL).categoryKey("model_blocks");

    /* Texture picker */
    public static final KeyCombo TEXTURE_PICKER_FIND = new KeyCombo("find", UIKeys.TEXTURE_KEYS_FIND_ALL, BBSInput.KEY_F, BBSInput.KEY_LEFT_CONTROL).categoryKey("texture_picker");
    public static final KeyCombo TEXTURE_PICKER_EDIT = new KeyCombo("edit", UIKeys.TEXTURE_KEYS_EDIT, BBSInput.KEY_O, BBSInput.KEY_LEFT_CONTROL).categoryKey("texture_picker");
    public static final KeyCombo TEXTURE_PICKER_OPEN_FOLDER = new KeyCombo("open_folder", UIKeys.TEXTURE_KEYS_OPEN_FOLDER, BBSInput.KEY_O, BBSInput.KEY_LEFT_CONTROL, BBSInput.KEY_LEFT_SHIFT).categoryKey("texture_picker");
}
