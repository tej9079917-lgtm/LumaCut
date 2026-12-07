package com.lumacut.desktop.input

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

enum class DesktopShortcutAction {
    TOGGLE_PLAY_PAUSE,
    SHUTTLE_REVERSE,
    SHUTTLE_PAUSE,
    SHUTTLE_FORWARD,
    STEP_FRAME_BACK,
    STEP_FRAME_FORWARD,
    JUMP_BACK_1S,
    JUMP_FORWARD_1S,
    JUMP_START,
    JUMP_END,
    SPLIT_AT_PLAYHEAD,
    TRIM_IN_TO_PLAYHEAD,
    TRIM_OUT_TO_PLAYHEAD,
    DUPLICATE_SELECTED,
    DELETE_SELECTED,
    TOGGLE_REVERSE_CLIP,
    INSERT_FREEZE_FRAME,
    TOGGLE_MUTE_ALL,
    TOGGLE_MAGNETIC_SNAP,
    ADD_MARKER,
    JUMP_PREV_MARKER,
    JUMP_NEXT_MARKER,
    ZOOM_IN,
    ZOOM_OUT,
    ZOOM_FIT,
    UNDO,
    REDO,
    SAVE_PROJECT,
    OPEN_PROJECT,
    TOGGLE_CHEATSHEET,
    SWITCH_WORKSPACE_MEDIA,
    SWITCH_WORKSPACE_CUT,
    SWITCH_WORKSPACE_EDIT,
    SWITCH_WORKSPACE_FUSION,
    SWITCH_WORKSPACE_COLOR,
    SWITCH_WORKSPACE_FAIRLIGHT,
    SWITCH_WORKSPACE_DELIVER
}

data class ShortcutSpec(
    val category: String,
    val keys: String,
    val label: String,
    val action: DesktopShortcutAction
)

data class KeyCombo(
    val key: Key,
    val ctrlOrMeta: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false
)

/**
 * Global NLE Keyboard Shortcut handler for LumaCut Windows Desktop.
 * Supports Standard NLE shortcuts, J/K/L shuttle, frame stepping, zoom,
 * markers, mute-all, save/load, and automatic text-input suppression.
 */
class DesktopKeyEventHandler(
    private val onAction: (DesktopShortcutAction) -> Unit
) {
    fun handleKeyEvent(event: KeyEvent, isTextInputFocused: Boolean = false): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val combo = KeyCombo(
            key = event.key,
            ctrlOrMeta = event.isCtrlPressed || event.isMetaPressed,
            shift = event.isShiftPressed,
            alt = event.isAltPressed
        )
        val action = resolveAction(combo, isTextInputFocused) ?: return false
        onAction(action)
        return true
    }

    companion object {
        fun resolveAction(
            combo: KeyCombo,
            isTextInputFocused: Boolean = false
        ): DesktopShortcutAction? {
            // Modifier-key shortcuts remain active even when a text box has focus
            if (combo.ctrlOrMeta && !combo.alt) {
                return when {
                    combo.key == Key.Z && combo.shift -> DesktopShortcutAction.REDO
                    combo.key == Key.Z -> DesktopShortcutAction.UNDO
                    combo.key == Key.Y -> DesktopShortcutAction.REDO
                    combo.key == Key.D -> DesktopShortcutAction.DUPLICATE_SELECTED
                    combo.key == Key.S -> DesktopShortcutAction.SAVE_PROJECT
                    combo.key == Key.O -> DesktopShortcutAction.OPEN_PROJECT
                    combo.key == Key.Equals || combo.key == Key.Plus || combo.key == Key.NumPadAdd -> DesktopShortcutAction.ZOOM_IN
                    combo.key == Key.Minus || combo.key == Key.NumPadSubtract -> DesktopShortcutAction.ZOOM_OUT
                    combo.key == Key.Zero -> DesktopShortcutAction.ZOOM_FIT
                    else -> null
                }
            }

            if (combo.key == Key.F1) return DesktopShortcutAction.TOGGLE_CHEATSHEET

            // Workspace switcher shortcuts (Alt+1..7 works globally; Shift+2..8 matches pro NLE page keys)
            if (combo.alt && !combo.ctrlOrMeta) {
                return when (combo.key) {
                    Key.One -> DesktopShortcutAction.SWITCH_WORKSPACE_MEDIA
                    Key.Two -> DesktopShortcutAction.SWITCH_WORKSPACE_CUT
                    Key.Three -> DesktopShortcutAction.SWITCH_WORKSPACE_EDIT
                    Key.Four -> DesktopShortcutAction.SWITCH_WORKSPACE_FUSION
                    Key.Five -> DesktopShortcutAction.SWITCH_WORKSPACE_COLOR
                    Key.Six -> DesktopShortcutAction.SWITCH_WORKSPACE_FAIRLIGHT
                    Key.Seven -> DesktopShortcutAction.SWITCH_WORKSPACE_DELIVER
                    else -> null
                }
            }

            // Never hijack bare keys while the user is typing in a text input field
            if (isTextInputFocused) return null

            if (combo.shift && !combo.ctrlOrMeta) {
                when (combo.key) {
                    Key.Two -> return DesktopShortcutAction.SWITCH_WORKSPACE_MEDIA
                    Key.Three -> return DesktopShortcutAction.SWITCH_WORKSPACE_CUT
                    Key.Four -> return DesktopShortcutAction.SWITCH_WORKSPACE_EDIT
                    Key.Five -> return DesktopShortcutAction.SWITCH_WORKSPACE_FUSION
                    Key.Six -> return DesktopShortcutAction.SWITCH_WORKSPACE_COLOR
                    Key.Seven -> return DesktopShortcutAction.SWITCH_WORKSPACE_FAIRLIGHT
                    Key.Eight -> return DesktopShortcutAction.SWITCH_WORKSPACE_DELIVER
                    else -> Unit
                }
            }

            return when {
                combo.key == Key.Spacebar -> DesktopShortcutAction.TOGGLE_PLAY_PAUSE
                combo.key == Key.J -> DesktopShortcutAction.SHUTTLE_REVERSE
                combo.key == Key.K -> DesktopShortcutAction.SHUTTLE_PAUSE
                combo.key == Key.L -> DesktopShortcutAction.SHUTTLE_FORWARD
                combo.key == Key.DirectionLeft && combo.shift -> DesktopShortcutAction.JUMP_BACK_1S
                combo.key == Key.DirectionRight && combo.shift -> DesktopShortcutAction.JUMP_FORWARD_1S
                combo.key == Key.DirectionLeft -> DesktopShortcutAction.STEP_FRAME_BACK
                combo.key == Key.DirectionRight -> DesktopShortcutAction.STEP_FRAME_FORWARD
                combo.key == Key.MoveHome -> DesktopShortcutAction.JUMP_START
                combo.key == Key.MoveEnd -> DesktopShortcutAction.JUMP_END
                combo.key == Key.S -> DesktopShortcutAction.SPLIT_AT_PLAYHEAD
                combo.key == Key.I -> DesktopShortcutAction.TRIM_IN_TO_PLAYHEAD
                combo.key == Key.O -> DesktopShortcutAction.TRIM_OUT_TO_PLAYHEAD
                combo.key == Key.Delete || combo.key == Key.Backspace -> DesktopShortcutAction.DELETE_SELECTED
                combo.key == Key.R -> DesktopShortcutAction.TOGGLE_REVERSE_CLIP
                combo.key == Key.F -> DesktopShortcutAction.INSERT_FREEZE_FRAME
                combo.key == Key.M -> DesktopShortcutAction.TOGGLE_MUTE_ALL
                combo.key == Key.N -> DesktopShortcutAction.TOGGLE_MAGNETIC_SNAP
                combo.key == Key.G -> DesktopShortcutAction.ADD_MARKER
                combo.key == Key.LeftBracket -> DesktopShortcutAction.JUMP_PREV_MARKER
                combo.key == Key.RightBracket -> DesktopShortcutAction.JUMP_NEXT_MARKER
                combo.key == Key.Equals || combo.key == Key.Plus || combo.key == Key.NumPadAdd -> DesktopShortcutAction.ZOOM_IN
                combo.key == Key.Minus || combo.key == Key.NumPadSubtract -> DesktopShortcutAction.ZOOM_OUT
                combo.key == Key.Z && combo.shift -> DesktopShortcutAction.ZOOM_FIT
                combo.key == Key.Slash && combo.shift -> DesktopShortcutAction.TOGGLE_CHEATSHEET
                else -> null
            }
        }

        val cheatsheet: List<ShortcutSpec> = listOf(
            ShortcutSpec("Transport & Shuttle", "Space", "Play / Pause", DesktopShortcutAction.TOGGLE_PLAY_PAUSE),
            ShortcutSpec("Transport & Shuttle", "J / K / L", "Shuttle Reverse / Pause / Fast Forward (1x→4x)", DesktopShortcutAction.SHUTTLE_FORWARD),
            ShortcutSpec("Transport & Shuttle", "← / →", "Step 1 Frame Back / Forward", DesktopShortcutAction.STEP_FRAME_FORWARD),
            ShortcutSpec("Transport & Shuttle", "Shift + ← / →", "Jump 1 Second Back / Forward", DesktopShortcutAction.JUMP_FORWARD_1S),
            ShortcutSpec("Transport & Shuttle", "Home / End", "Jump to Timeline Start / End", DesktopShortcutAction.JUMP_START),

            ShortcutSpec("Editing & Cuts", "S", "Split Clip at Playhead", DesktopShortcutAction.SPLIT_AT_PLAYHEAD),
            ShortcutSpec("Editing & Cuts", "I / O", "Trim Clip In / Out to Playhead", DesktopShortcutAction.TRIM_IN_TO_PLAYHEAD),
            ShortcutSpec("Editing & Cuts", "Ctrl + D", "Duplicate Selected Clip", DesktopShortcutAction.DUPLICATE_SELECTED),
            ShortcutSpec("Editing & Cuts", "Delete / Backspace", "Ripple Delete Selected Item", DesktopShortcutAction.DELETE_SELECTED),
            ShortcutSpec("Editing & Cuts", "R", "Toggle Clip Reverse", DesktopShortcutAction.TOGGLE_REVERSE_CLIP),
            ShortcutSpec("Editing & Cuts", "F", "Insert Freeze Frame at Playhead", DesktopShortcutAction.INSERT_FREEZE_FRAME),

            ShortcutSpec("Timeline & Audio", "M", "Toggle Mute All Imported Videos", DesktopShortcutAction.TOGGLE_MUTE_ALL),
            ShortcutSpec("Timeline & Audio", "N", "Toggle Magnetic Playhead Snap", DesktopShortcutAction.TOGGLE_MAGNETIC_SNAP),
            ShortcutSpec("Timeline & Audio", "+ / - / Ctrl+Wheel", "Zoom Timeline In / Out (Frame Accurate)", DesktopShortcutAction.ZOOM_IN),
            ShortcutSpec("Timeline & Audio", "Shift + Z", "Fit Entire Timeline to View", DesktopShortcutAction.ZOOM_FIT),
            ShortcutSpec("Timeline & Audio", "G / [ / ]", "Add Marker / Jump Prev & Next Marker", DesktopShortcutAction.ADD_MARKER),

            ShortcutSpec("History & Project", "Ctrl + Z / Ctrl + Y", "Undo / Redo", DesktopShortcutAction.UNDO),
            ShortcutSpec("History & Project", "Ctrl + S / Ctrl + O", "Save / Open .lumacut.json Project", DesktopShortcutAction.SAVE_PROJECT),
            ShortcutSpec("Workspaces", "Shift+2..8 / Alt+1..7", "Switch Media, Cut, Edit, Fusion, Color, Fairlight, Deliver", DesktopShortcutAction.SWITCH_WORKSPACE_EDIT),
            ShortcutSpec("History & Project", "? or F1", "Toggle Keyboard Shortcuts Cheatsheet", DesktopShortcutAction.TOGGLE_CHEATSHEET)
        )
    }
}
