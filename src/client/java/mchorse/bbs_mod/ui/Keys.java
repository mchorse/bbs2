package mchorse.bbs_mod.ui;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.keys.KeyCombo;
import mchorse.bbs_mod.graphics.window.Input;

/**
 * IF THE KEYS DON'T APPEAR IN THE CONFIGURATION MENU, you used wrong constructor!
 * Use {@link KeyCombo#KeyCombo(String, IKey, int...)} intead of {@link KeyCombo#KeyCombo(IKey, int...)}!
 */
public class Keys
{
    /* General */
    public static final KeyCombo DESELECT = new KeyCombo("deselect", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_DESELECT, Input.KEY_D, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo KEYBINDS = new KeyCombo("keybinds", UIKeys.KEYS_LIST, Input.KEY_F9);
    public static final KeyCombo NEXT = new KeyCombo("next", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_NEXT, Input.KEY_RIGHT).repeatable();
    public static final KeyCombo PLAUSE = new KeyCombo("plause", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PLAUSE, Input.KEY_SPACE);
    public static final KeyCombo PREV = new KeyCombo("prev", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PREV, Input.KEY_LEFT).repeatable();
    public static final KeyCombo REDO = new KeyCombo("redo", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_REDO, Input.KEY_Y, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo UNDO = new KeyCombo("undo", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_UNDO, Input.KEY_Z, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo COPY = new KeyCombo("copy", UIKeys.GENERAL_COPY, Input.KEY_C, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo CUT = new KeyCombo("cut", UIKeys.GENERAL_CUT, Input.KEY_X, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo PASTE = new KeyCombo("paste", UIKeys.GENERAL_PASTE, Input.KEY_V, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo PRESETS = new KeyCombo("presets", UIKeys.GENERAL_PRESETS, Input.KEY_V, Input.KEY_LEFT_SHIFT, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo SAVE = new KeyCombo("save", UIKeys.GENERAL_SAVE, Input.KEY_S, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo DELETE = new KeyCombo("delete", UIKeys.GENERAL_REMOVE, Input.KEY_DELETE);
    public static final KeyCombo CONFIRM = new KeyCombo("confirm", UIKeys.GENERAL_CONFIRM, Input.KEY_ENTER, Input.KEY_LEFT_CONTROL);
    public static final KeyCombo CLOSE = new KeyCombo("close", UIKeys.GENERAL_CLOSE, Input.KEY_ESCAPE);

    /* Camera editor */
    public static final KeyCombo ADD_AT_CURSOR = new KeyCombo("add_at_cursor", UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_CURSOR, Input.KEY_A, Input.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo ADD_AT_TICK = new KeyCombo("add_at_tick", UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_AT_TICK, Input.KEY_A, Input.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo ADD_ON_TOP = new KeyCombo("add_on_top", UIKeys.CAMERA_TIMELINE_CONTEXT_ADD_ON_TOP, Input.KEY_A, Input.KEY_LEFT_SHIFT, Input.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo ADD_MARKER = new KeyCombo("add_marker", UIKeys.FILM_MARKER_ADD, Input.KEY_G, Input.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo CLIP_CUT = new KeyCombo("clip_cut", UIKeys.CAMERA_TIMELINE_CONTEXT_CUT, Input.KEY_C, Input.KEY_LEFT_ALT).categoryKey("camera");
    public static final KeyCombo CLIP_DURATION = new KeyCombo("clip_duration", UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT_DURATION, Input.KEY_M).categoryKey("camera");
    public static final KeyCombo CLIP_ENABLE = new KeyCombo("clip_enable", UIKeys.CAMERA_TIMELINE_KEYS_ENABLED, Input.KEY_J).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_ALL = new KeyCombo("clip_select_all", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_ALL, Input.KEY_A, Input.KEY_LEFT_CONTROL).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_TRACK = new KeyCombo("clip_select_track", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_TRACK, Input.KEY_A, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_TRACK_BEFORE = new KeyCombo("clip_select_track_before", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_TRACK_BEFORE, Input.KEY_COMMA, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_TRACK_AFTER = new KeyCombo("clip_select_track_after", UIKeys.CAMERA_EDITOR_KEYS_CLIPS_SELECT_TRACK_AFTER, Input.KEY_PERIOD, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SCALE_TIME = new KeyCombo("clip_scale_time", UIKeys.KEYFRAMES_KEYS_SCALE_TIME, Input.KEY_V).categoryKey("camera");
    public static final KeyCombo CLIP_SHIFT = new KeyCombo("clip_shift", UIKeys.CAMERA_TIMELINE_CONTEXT_SHIFT, Input.KEY_S, Input.KEY_LEFT_SHIFT).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_AFTER = new KeyCombo("clip_select_after", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_SELECT_AFTER, Input.KEY_PERIOD, Input.KEY_LEFT_CONTROL).categoryKey("camera");
    public static final KeyCombo CLIP_SELECT_BEFORE = new KeyCombo("clip_select_before", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_SELECT_BEFORE, Input.KEY_COMMA, Input.KEY_LEFT_CONTROL).categoryKey("camera");
    public static final KeyCombo FLIGHT = new KeyCombo("flight", UIKeys.CAMERA_EDITOR_KEYS_MODES_FLIGHT, Input.KEY_F).categoryKey("camera");
    public static final KeyCombo LOOPING = new KeyCombo("looping", UIKeys.CAMERA_EDITOR_KEYS_MODES_LOOPING, Input.KEY_L).categoryKey("camera");
    public static final KeyCombo LOOPING_SET_MAX = new KeyCombo("looping_set_max", UIKeys.CAMERA_EDITOR_KEYS_LOOPING_SET_MAX, Input.KEY_RIGHT_BRACKET).categoryKey("camera");
    public static final KeyCombo LOOPING_SET_MIN = new KeyCombo("looping_set_min", UIKeys.CAMERA_EDITOR_KEYS_LOOPING_SET_MIN, Input.KEY_LEFT_BRACKET).categoryKey("camera");
    public static final KeyCombo NEXT_CLIP = new KeyCombo("next_clip", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_NEXT_CLIP, Input.KEY_RIGHT, Input.KEY_LEFT_SHIFT).repeatable().categoryKey("camera");
    public static final KeyCombo PREV_CLIP = new KeyCombo("prev_clip", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_PREV_CLIP, Input.KEY_LEFT, Input.KEY_LEFT_SHIFT).repeatable().categoryKey("camera");
    public static final KeyCombo JUMP_FORWARD = new KeyCombo("jump_forward", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_JUMP_FORWARD, Input.KEY_UP).repeatable().categoryKey("camera");
    public static final KeyCombo JUMP_BACKWARD = new KeyCombo("jump_backward", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_JUMP_BACKWARD, Input.KEY_DOWN).repeatable().categoryKey("camera");
    public static final KeyCombo FADE_IN = new KeyCombo("fade_in", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FADE_IN, Input.KEY_COMMA).categoryKey("camera");
    public static final KeyCombo FADE_OUT = new KeyCombo("fade_out", UIKeys.CAMERA_EDITOR_KEYS_EDITOR_FADE_OUT, Input.KEY_PERIOD).categoryKey("camera");

    /* Flight mode keybinds */
    public static final KeyCombo FLIGHT_FORWARD = new KeyCombo("flight_forward", UIKeys.CAMERA_FLIGHT_FLIGHT_FORWARD, Input.KEY_W).categoryKey("flight");
    public static final KeyCombo FLIGHT_BACKWARD = new KeyCombo("flight_backward", UIKeys.CAMERA_FLIGHT_FLIGHT_BACKWARD, Input.KEY_S).categoryKey("flight");
    public static final KeyCombo FLIGHT_LEFT = new KeyCombo("flight_left", UIKeys.CAMERA_FLIGHT_FLIGHT_LEFT, Input.KEY_A).categoryKey("flight");
    public static final KeyCombo FLIGHT_RIGHT = new KeyCombo("flight_right", UIKeys.CAMERA_FLIGHT_FLIGHT_RIGHT, Input.KEY_D).categoryKey("flight");
    public static final KeyCombo FLIGHT_UP = new KeyCombo("flight_up", UIKeys.CAMERA_FLIGHT_FLIGHT_UP, Input.KEY_SPACE).categoryKey("flight");
    public static final KeyCombo FLIGHT_DOWN = new KeyCombo("flight_down", UIKeys.CAMERA_FLIGHT_FLIGHT_DOWN, Input.KEY_LEFT_SHIFT).categoryKey("flight");
    public static final KeyCombo FLIGHT_TILT_UP = new KeyCombo("flight_tilt_up", UIKeys.CAMERA_FLIGHT_FLIGHT_TILT_UP, Input.KEY_UP).categoryKey("flight");
    public static final KeyCombo FLIGHT_TILT_DOWN = new KeyCombo("flight_tilt_down", UIKeys.CAMERA_FLIGHT_FLIGHT_TILT_DOWN, Input.KEY_DOWN).categoryKey("flight");
    public static final KeyCombo FLIGHT_PAN_LEFT = new KeyCombo("flight_pan_left", UIKeys.CAMERA_FLIGHT_FLIGHT_PAN_LEFT, Input.KEY_LEFT).categoryKey("flight");
    public static final KeyCombo FLIGHT_PAN_RIGHT = new KeyCombo("flight_pan_right", UIKeys.CAMERA_FLIGHT_FLIGHT_PAN_RIGHT, Input.KEY_RIGHT).categoryKey("flight");

    /* Dashboard */
    public static final KeyCombo CYCLE_PANELS = new KeyCombo("cycle_panels", UIKeys.DASHBOARD_KEYS_CYCLE_PANELS, Input.KEY_TAB).categoryKey("dashboard");
    public static final KeyCombo OPEN_DATA_MANAGER = new KeyCombo("data_manager", UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER, Input.KEY_N).categoryKey("dashboard");
    public static final KeyCombo OPEN_NEW_TAB = new KeyCombo("new_tab", UIKeys.PANELS_KEYS_OPEN_NEW_TAB, Input.KEY_N, Input.KEY_LEFT_CONTROL).categoryKey("dashboard");
    public static final KeyCombo OPEN_UTILITY_PANEL = new KeyCombo("utility_panel", UIKeys.UTILITY_TITLE, Input.KEY_F6).categoryKey("dashboard");
    public static final KeyCombo TOGGLE_DEBUG = new KeyCombo("toggle_debug", UIKeys.DASHBOARD_KEYS_TOGGLE_DEBUG, Input.KEY_F5).categoryKey("dashboard");
    public static final KeyCombo TOGGLE_VISIBILITY = new KeyCombo("toggle", UIKeys.DASHBOARD_CONTEXT_TOGGLE_VISIBILITY, Input.KEY_F1).categoryKey("dashboard");

    /* Audio editor */
    public static final KeyCombo AUDIO_GAIN = new KeyCombo("audio_gain", UIKeys.AUDIO_CONTEXT_GAIN, Input.KEY_G, Input.KEY_LEFT_CONTROL).categoryKey("audio");
    public static final KeyCombo AUDIO_FADE_IN = new KeyCombo("audio_fade_in", UIKeys.AUDIO_CONTEXT_FADE_IN, Input.KEY_F, Input.KEY_LEFT_CONTROL).categoryKey("audio");
    public static final KeyCombo AUDIO_FADE_OUT = new KeyCombo("audio_fade_out", UIKeys.AUDIO_CONTEXT_FADE_OUT, Input.KEY_F, Input.KEY_LEFT_SHIFT, Input.KEY_LEFT_CONTROL).categoryKey("audio");

    /* Forms */
    public static final KeyCombo FORMS_FOCUS = new KeyCombo("focus", UIKeys.FORMS_LIST_CONTEXT_FOCUS, Input.KEY_F, Input.KEY_LEFT_CONTROL).categoryKey("forms");
    public static final KeyCombo FORMS_PICK = new KeyCombo("pick", UIKeys.GENERAL_PICK, Input.KEY_P).categoryKey("forms");
    public static final KeyCombo FORMS_EDIT = new KeyCombo("edit", UIKeys.GENERAL_EDIT, Input.KEY_E).categoryKey("forms");
    public static final KeyCombo FORMS_PICK_ALT = new KeyCombo("pick_alt", UIKeys.GENERAL_PICK, Input.KEY_P, Input.KEY_LEFT_SHIFT).categoryKey("forms");
    public static final KeyCombo FORMS_EDIT_ALT = new KeyCombo("edit_alt", UIKeys.GENERAL_EDIT, Input.KEY_E, Input.KEY_LEFT_SHIFT).categoryKey("forms");
    public static final KeyCombo FORMS_PICK_TEXTURE = new KeyCombo("pick_texture", UIKeys.FORMS_EDITOR_MODEL_PICK_TEXTURE, Input.KEY_P, Input.KEY_LEFT_SHIFT).categoryKey("forms");
    public static final KeyCombo FORMS_OPEN_STATES_EDITOR = new KeyCombo("open_states_editor", UIKeys.FORMS_EDITOR_STATES_OPEN, Input.KEY_BACKSLASH).categoryKey("forms");
    public static final KeyCombo FORMS_TOGGLE_BODY_PART_GIZMO = new KeyCombo("toggle_body_part_gizmo", UIKeys.FORMS_EDITOR_BODY_PART_GIZMO, Input.KEY_Q, Input.KEY_LEFT_CONTROL).categoryKey("forms");

    /* Pixel editor */
    public static final KeyCombo PIXEL_ALPHA_LOCK = new KeyCombo("alpha_lock", UIKeys.TEXTURES_ALPHA_LOCK, Input.KEY_T).categoryKey("pixels");
    public static final KeyCombo PIXEL_MIRROR = new KeyCombo("mirror", UIKeys.TEXTURES_MODEL_MIRROR, Input.KEY_F, Input.KEY_LEFT_SHIFT).categoryKey("pixels");
    public static final KeyCombo PIXEL_SWAP = new KeyCombo("swap", UIKeys.TEXTURES_KEYS_SWAP, Input.KEY_X).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_BRUSH = new KeyCombo("tool_brush", UIKeys.TEXTURES_KEYS_TOOL_BRUSH, Input.KEY_B).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_ERASER = new KeyCombo("tool_eraser", UIKeys.TEXTURES_KEYS_TOOL_ERASER, Input.KEY_E).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_MOVE = new KeyCombo("tool_move", UIKeys.TEXTURES_KEYS_TOOL_MOVE, Input.KEY_V).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_FILL = new KeyCombo("tool_fill", UIKeys.TEXTURES_KEYS_TOOL_FILL, Input.KEY_F).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_GRADIENT = new KeyCombo("tool_gradient", UIKeys.TEXTURES_KEYS_TOOL_GRADIENT, Input.KEY_G).categoryKey("pixels");
    public static final KeyCombo PIXEL_TOOL_SELECTION = new KeyCombo("tool_selection", UIKeys.TEXTURES_TOOLS_SELECTION, Input.KEY_M).categoryKey("pixels");
    public static final KeyCombo PIXEL_DESELECT = new KeyCombo("deselect", UIKeys.TEXTURES_DESELECT, Input.KEY_D, Input.KEY_LEFT_CONTROL).categoryKey("pixels");
    public static final KeyCombo PIXEL_INVERT_SELECTION = new KeyCombo("invert_selection", UIKeys.TEXTURES_SELECTION_INVERT, Input.KEY_I, Input.KEY_LEFT_CONTROL).categoryKey("pixels");
    public static final KeyCombo PIXEL_COPY_HEX = new KeyCombo("copy_hex", UIKeys.TEXTURES_VIEWER_CONTEXT_COPY_HEX, Input.KEY_C, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("pixels");
    public static final KeyCombo PIXEL_BRUSH_DEC = new KeyCombo("brush_dec", UIKeys.TEXTURES_KEYS_BRUSH_DEC, Input.KEY_LEFT_BRACKET).repeatable().categoryKey("pixels");
    public static final KeyCombo PIXEL_BRUSH_INC = new KeyCombo("brush_inc", UIKeys.TEXTURES_KEYS_BRUSH_INC, Input.KEY_RIGHT_BRACKET).repeatable().categoryKey("pixels");
    public static final KeyCombo PIXEL_VIEW_ALL = new KeyCombo("view_all", UIKeys.TEXTURES_KEYS_VIEW_ALL, Input.KEY_HOME).categoryKey("pixels");
    public static final KeyCombo PIXEL_MODEL_HIDE = new KeyCombo("model_hide", UIKeys.TEXTURES_KEYS_MODEL_HIDE, -Input.MOUSE_BUTTON_4).categoryKey("pixels");
    public static final KeyCombo PIXEL_MODEL_ISOLATE = new KeyCombo("model_isolate", UIKeys.TEXTURES_KEYS_MODEL_ISOLATE, -Input.MOUSE_BUTTON_5).categoryKey("pixels");
    public static final KeyCombo PIXEL_MODEL_SHOW_ALL = new KeyCombo("model_show_all", UIKeys.TEXTURES_MODEL_SHOW_ALL, Input.KEY_H, Input.KEY_LEFT_ALT).categoryKey("pixels");

    /* Keyframes */
    public static final KeyCombo KEYFRAMES_MAXIMIZE = new KeyCombo("maximize", UIKeys.KEYFRAMES_CONTEXT_MAXIMIZE, Input.KEY_HOME).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_ALL = new KeyCombo("select_all", UIKeys.KEYFRAMES_CONTEXT_SELECT_ALL, Input.KEY_A, Input.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_DESELECT = new KeyCombo("deselect", UIKeys.KEYFRAMES_KEYS_DESELECT, Input.KEY_D, Input.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_TRACK = new KeyCombo("select_track", UIKeys.KEYFRAMES_KEYS_SELECT_TRACK, Input.KEY_A, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_TRACK_LEFT = new KeyCombo("select_track_left", UIKeys.KEYFRAMES_KEYS_SELECT_TRACK_LEFT, Input.KEY_COMMA, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_TRACK_RIGHT = new KeyCombo("select_track_right", UIKeys.KEYFRAMES_KEYS_SELECT_TRACK_RIGHT, Input.KEY_PERIOD, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_INTERP = new KeyCombo("interp", UIKeys.KEYFRAMES_KEYS_TOGGLE_INTERP, Input.KEY_T, Input.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_MOTION_SHIFT = new KeyCombo("motion_shift", UIKeys.KEYFRAMES_KEYS_TOGGLE_MOTION_SHIFT, Input.KEY_V, Input.KEY_LEFT_ALT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_LEFT = new KeyCombo("select_left", UIKeys.KEYFRAMES_KEYS_SELECT_LEFT, Input.KEY_COMMA, Input.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_RIGHT = new KeyCombo("select_right", UIKeys.KEYFRAMES_KEYS_SELECT_RIGHT, Input.KEY_PERIOD, Input.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_SAME = new KeyCombo("select_same", UIKeys.KEYFRAMES_KEYS_SELECT_SAME, Input.KEY_L).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SCALE_TIME = new KeyCombo("scale_time", UIKeys.KEYFRAMES_KEYS_SCALE_TIME, Input.KEY_V).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_STACK_KEYFRAMES = new KeyCombo("stack_keyframes", UIKeys.KEYFRAMES_KEYS_STACK_KEYFRAMES, Input.KEY_B).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_PREV = new KeyCombo("select_prev", UIKeys.KEYFRAMES_KEYS_SELECT_PREV, Input.KEY_LEFT_BRACKET).repeatable().categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SELECT_NEXT = new KeyCombo("select_next", UIKeys.KEYFRAMES_KEYS_SELECT_NEXT, Input.KEY_RIGHT_BRACKET).repeatable().categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SPREAD = new KeyCombo("spread", UIKeys.KEYFRAMES_CONTEXT_SPREAD, Input.KEY_B, Input.KEY_LEFT_ALT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_ADJUST_VALUES = new KeyCombo("adjust_values", UIKeys.KEYFRAMES_CONTEXT_ADJUST_VALUES, Input.KEY_N, Input.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_FLIP = new KeyCombo("flip", UIKeys.KEYFRAMES_CONTEXT_FLIP, Input.KEY_F, Input.KEY_LEFT_CONTROL).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_SHIFT = new KeyCombo("shift", UIKeys.KEYFRAMES_KEYS_SHIFT, Input.KEY_S, Input.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_ADD_KEYFRAME = new KeyCombo("add_keyframe", UIKeys.FILM_ADD_KEYFRAME, Input.KEY_A, Input.KEY_LEFT_ALT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_ADD_KEYFRAME_COLUMN = new KeyCombo("add_keyframe_column", UIKeys.FILM_ADD_KEYFRAME_COLUMN, Input.KEY_A, Input.KEY_LEFT_ALT, Input.KEY_LEFT_SHIFT).categoryKey("keyframes");
    public static final KeyCombo KEYFRAMES_FLIP_POSE = new KeyCombo("flip_pose", UIKeys.FILM_FLIP_POSE_KEYFRAMES, Input.KEY_F, Input.KEY_LEFT_SHIFT, Input.KEY_LEFT_CONTROL).categoryKey("keyframes");

    /* Transformations */
    public static final KeyCombo TRANSFORMATIONS_TRANSLATE = new KeyCombo("translate", UIKeys.TRANSFORMS_TRANSLATE, Input.KEY_G).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_SCALE = new KeyCombo("scale", UIKeys.TRANSFORMS_SCALE, Input.KEY_S).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_ROTATE = new KeyCombo("rotate", UIKeys.TRANSFORMS_ROTATE, Input.KEY_R).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_X = new KeyCombo("x", UIKeys.GENERAL_X, Input.KEY_X).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_Y = new KeyCombo("y", UIKeys.GENERAL_Y, Input.KEY_Y).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_Z = new KeyCombo("z", UIKeys.GENERAL_Z, Input.KEY_Z).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_TOGGLE_AXES = new KeyCombo("toggle_axes", UIKeys.TRANSFORMS_KEYS_TOGGLE_AXES, Input.KEY_F8).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_HIDE_GIZMO = new KeyCombo("hide_gizmo", UIKeys.TRANSFORMS_KEYS_HIDE_GIZMO, Input.KEY_LEFT_ALT).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_TOGGLE_SPACE = new KeyCombo("toggle_space", UIKeys.TRANSFORMS_KEYS_TOGGLE_SPACE, Input.KEY_Q).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_TOGGLE_FIX = new KeyCombo("toggle_fix", UIKeys.TRANSFORMS_KEYS_TOGGLE_FIX, Input.KEY_Y).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_MIRROR_EDIT = new KeyCombo("mirror_edit", UIKeys.TRANSFORMS_KEYS_MIRROR_EDIT, Input.KEY_F, Input.KEY_LEFT_SHIFT).categoryKey("transformations");
    public static final KeyCombo TRANSFORMATIONS_RESET = new KeyCombo("reset", UIKeys.TRANSFORMS_CONTEXT_RESET, Input.KEY_R, Input.KEY_LEFT_SHIFT).categoryKey("transformations");

    /* Film controller */
    public static final KeyCombo FILM_CONTROLLER_START_RECORDING = new KeyCombo("start_recording", UIKeys.FILM_CONTROLLER_KEYS_START_RECORDING, Input.KEY_R, Input.KEY_LEFT_CONTROL).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_INSERT_FRAME = new KeyCombo("insert_frame", UIKeys.FILM_CONTROLLER_KEYS_INSERT_FRAME, Input.KEY_I).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_CONTROL = new KeyCombo("toggle_control", UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_CONTROL, Input.KEY_H).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_ORBIT_MODE = new KeyCombo("toggle_orbit_mode", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE, Input.KEY_F3).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TELEPORT_ORBIT = new KeyCombo("teleport_orbit_record", UIKeys.FILM_CONTROLLER_KEYS_TELEPORT_ORBIT, Input.KEY_C).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ATTACH_ORBIT = new KeyCombo("attach_orbit_record", UIKeys.FILM_CONTROLLER_KEYS_ATTACH_ORBIT, Input.KEY_Z, Input.KEY_LEFT_SHIFT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_MOVE_REPLAY_TO_CURSOR = new KeyCombo("move_replay_to_cursor", UIKeys.FILM_CONTROLLER_KEYS_MOVE_REPLAY_TO_CURSOR, Input.KEY_G, Input.KEY_LEFT_CONTROL).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_RESTART_ACTIONS = new KeyCombo("restart_actions", UIKeys.FILM_CONTROLLER_KEYS_RESTART_ACTIONS, Input.KEY_R, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_ONION_SKIN = new KeyCombo("toggle_onion_skin", UIKeys.FILM_CONTROLLER_ONION_SKIN_KEYS_TOGGLE, Input.KEY_O).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_MOTION_PATH = new KeyCombo("toggle_motion_path", UIKeys.FILM_CONTROLLER_MOTION_PATH_KEYS_TOGGLE, Input.KEY_M, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_MOTION_PATH_PIN = new KeyCombo("toggle_motion_path_pin", UIKeys.FILM_CONTROLLER_MOTION_PATH_KEYS_TOGGLE_PIN, Input.KEY_M, Input.KEY_LEFT_ALT, Input.KEY_LEFT_SHIFT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_AUTO_KEY = new KeyCombo("toggle_auto_key", UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_AUTO_KEY, Input.KEY_T).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_TOGGLE_MULTI_EDIT = new KeyCombo("toggle_multi_edit", UIKeys.FILM_CONTROLLER_KEYS_TOGGLE_MULTI_EDIT, Input.KEY_T, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CYCLE_EDITORS = new KeyCombo("cycle_editors", UIKeys.FILM_CONTROLLER_KEYS_CYCLE_EDITORS, Input.KEY_GRAVE_ACCENT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CYCLE_TABS = new KeyCombo("cycle_tabs", UIKeys.FILM_CONTROLLER_KEYS_CYCLE_TABS, Input.KEY_TAB, Input.KEY_LEFT_CONTROL).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_PREV_REPLAY = new KeyCombo("prev_replay", UIKeys.FILM_CONTROLLER_KEYS_PREV_REPLAY, Input.KEY_PAGE_UP).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_NEXT_REPLAY = new KeyCombo("next_replay", UIKeys.FILM_CONTROLLER_KEYS_NEXT_REPLAY, Input.KEY_PAGE_DOWN).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_CAMERA = new KeyCombo("camera_mode_camera", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_CAMERA), Input.KEY_1).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_ORBIT = new KeyCombo("camera_mode_orbit", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_ORBIT), Input.KEY_2).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_FIRST_PERSON = new KeyCombo("camera_mode_first_person", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_FIRST_PERSON), Input.KEY_3).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_THIRD_PERSON_BACK = new KeyCombo("camera_mode_third_person_back", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_BACK), Input.KEY_4).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_CAMERA_MODE_THIRD_PERSON_FRONT = new KeyCombo("camera_mode_third_person_front", UIKeys.FILM_CONTROLLER_KEYS_CHANGE_CAMERA_MODE_TO.format(UIKeys.FILM_REPLAY_ORBIT_THIRD_PERSON_FRONT), Input.KEY_5).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_FRONT = new KeyCombo("orbit_view_front", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_FRONT), Input.KEY_1, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_BACK = new KeyCombo("orbit_view_back", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_BACK), Input.KEY_2, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_LEFT = new KeyCombo("orbit_view_left", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_LEFT), Input.KEY_3, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_RIGHT = new KeyCombo("orbit_view_right", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_RIGHT), Input.KEY_4, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_TOP = new KeyCombo("orbit_view_top", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_TOP), Input.KEY_5, Input.KEY_LEFT_ALT).categoryKey("film_controller");
    public static final KeyCombo FILM_CONTROLLER_ORBIT_VIEW_BOTTOM = new KeyCombo("orbit_view_bottom", UIKeys.FILM_CONTROLLER_KEYS_ORBIT_VIEW.format(UIKeys.FILM_CONTROLLER_ORBIT_VIEW_BOTTOM), Input.KEY_6, Input.KEY_LEFT_ALT).categoryKey("film_controller");

    /* Replays editor */
    public static final KeyCombo REPLAYS_DUPE = new KeyCombo("replays_dupe", UIKeys.SCENE_REPLAYS_CONTEXT_DUPE, Input.KEY_D, Input.KEY_LEFT_CONTROL).categoryKey("replays_editor");
    public static final KeyCombo REPLAYS_SELECT_ALL = new KeyCombo("replays_select_all", UIKeys.KEYFRAMES_CONTEXT_SELECT_ALL, Input.KEY_A, Input.KEY_LEFT_CONTROL).categoryKey("replays_editor");

    /* Animation layers (film replay dope sheet) */
    public static final KeyCombo FILM_LAYER_BASE = new KeyCombo("film_layer_base", UIKeys.FILM_LAYERS_SELECT_BASE, Input.KEY_1, Input.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_1 = new KeyCombo("film_layer_1", UIKeys.FILM_LAYERS_SELECT_1, Input.KEY_2, Input.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_2 = new KeyCombo("film_layer_2", UIKeys.FILM_LAYERS_SELECT_2, Input.KEY_3, Input.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_3 = new KeyCombo("film_layer_3", UIKeys.FILM_LAYERS_SELECT_3, Input.KEY_4, Input.KEY_LEFT_SHIFT).categoryKey("animation_layers");
    public static final KeyCombo FILM_LAYER_4 = new KeyCombo("film_layer_4", UIKeys.FILM_LAYERS_SELECT_4, Input.KEY_5, Input.KEY_LEFT_SHIFT).categoryKey("animation_layers");

    /* Recording groups */
    public static final KeyCombo RECORDING_GROUP_ALL = new KeyCombo("all", UIKeys.FILM_GROUPS_ALL, Input.KEY_1).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_LEFT_STICK = new KeyCombo("left_stick", UIKeys.FILM_GROUPS_LEFT_STICK, Input.KEY_2).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_RIGHT_STICK = new KeyCombo("right_stick", UIKeys.FILM_GROUPS_RIGHT_STICK, Input.KEY_3).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_TRIGGERS = new KeyCombo("triggers", UIKeys.FILM_GROUPS_TRIGGERS, Input.KEY_4).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_EXTRA_1 = new KeyCombo("extra_1", UIKeys.FILM_GROUPS_EXTRA_1, Input.KEY_5).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_EXTRA_2 = new KeyCombo("extra_2", UIKeys.FILM_GROUPS_EXTRA_2, Input.KEY_6).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_ONLY_POSITION = new KeyCombo("only_position", UIKeys.FILM_GROUPS_ONLY_POSITION, Input.KEY_7).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_ONLY_ROTATION = new KeyCombo("only_rotation", UIKeys.FILM_GROUPS_ONLY_ROTATION, Input.KEY_8).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_POS_ROT = new KeyCombo("pos_rot", UIKeys.FILM_GROUPS_ONLY_POS_ROT, Input.KEY_9).categoryKey("recording_groups");
    public static final KeyCombo RECORDING_GROUP_OUTSIDE = new KeyCombo("outside", UIKeys.FILM_GROUPS_OUTSIDE, Input.KEY_R).categoryKey("recording_groups");

    /* Model block editor */
    public static final KeyCombo MODEL_BLOCKS_MOVE_TO = new KeyCombo("move_to", UIKeys.MODEL_BLOCKS_KEYS_MOVE_TO, Input.KEY_G, Input.KEY_LEFT_CONTROL).categoryKey("model_blocks");
    public static final KeyCombo MODEL_BLOCKS_TOGGLE_RENDERING = new KeyCombo("toggle_rendering", UIKeys.MODEL_BLOCKS_KEYS_TOGGLE_RENDERING, Input.KEY_F7).categoryKey("model_blocks");
    public static final KeyCombo MODEL_BLOCKS_TELEPORT = new KeyCombo("teleport", UIKeys.MODEL_BLOCKS_KEYS_TELEPORT, Input.KEY_T, Input.KEY_LEFT_CONTROL).categoryKey("model_blocks");

    /* Texture picker */
    public static final KeyCombo TEXTURE_PICKER_FIND = new KeyCombo("find", UIKeys.TEXTURE_KEYS_FIND_ALL, Input.KEY_F, Input.KEY_LEFT_CONTROL).categoryKey("texture_picker");
    public static final KeyCombo TEXTURE_PICKER_EDIT = new KeyCombo("edit", UIKeys.TEXTURE_KEYS_EDIT, Input.KEY_O, Input.KEY_LEFT_CONTROL).categoryKey("texture_picker");
    public static final KeyCombo TEXTURE_PICKER_OPEN_FOLDER = new KeyCombo("open_folder", UIKeys.TEXTURE_KEYS_OPEN_FOLDER, Input.KEY_O, Input.KEY_LEFT_CONTROL, Input.KEY_LEFT_SHIFT).categoryKey("texture_picker");
}
