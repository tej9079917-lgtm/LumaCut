package com.lumacut.desktop

import androidx.compose.ui.input.key.Key
import com.lumacut.desktop.input.DesktopKeyEventHandler
import com.lumacut.desktop.input.DesktopShortcutAction
import com.lumacut.desktop.input.KeyCombo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopKeyEventHandlerTest {

    @Test
    fun standardNleShortcuts_mapToExpectedActions() {
        assertEquals(DesktopShortcutAction.TOGGLE_PLAY_PAUSE, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Spacebar)))
        assertEquals(DesktopShortcutAction.SHUTTLE_REVERSE, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.J)))
        assertEquals(DesktopShortcutAction.SHUTTLE_PAUSE, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.K)))
        assertEquals(DesktopShortcutAction.SHUTTLE_FORWARD, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.L)))
        assertEquals(DesktopShortcutAction.SPLIT_AT_PLAYHEAD, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.S)))
        assertEquals(DesktopShortcutAction.TRIM_IN_TO_PLAYHEAD, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.I)))
        assertEquals(DesktopShortcutAction.TRIM_OUT_TO_PLAYHEAD, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.O)))
        assertEquals(DesktopShortcutAction.UNDO, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Z, ctrlOrMeta = true)))
        assertEquals(DesktopShortcutAction.REDO, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Y, ctrlOrMeta = true)))
        assertEquals(DesktopShortcutAction.REDO, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Z, ctrlOrMeta = true, shift = true)))
        assertEquals(DesktopShortcutAction.DUPLICATE_SELECTED, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.D, ctrlOrMeta = true)))
        assertEquals(DesktopShortcutAction.TOGGLE_MUTE_ALL, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.M)))
        assertEquals(DesktopShortcutAction.TOGGLE_MAGNETIC_SNAP, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.N)))
        assertEquals(DesktopShortcutAction.ADD_MARKER, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.G)))
        assertEquals(DesktopShortcutAction.TOGGLE_REVERSE_CLIP, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.R)))
        assertEquals(DesktopShortcutAction.INSERT_FREEZE_FRAME, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.F)))
        assertEquals(DesktopShortcutAction.ZOOM_FIT, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Z, shift = true)))
        assertEquals(DesktopShortcutAction.SAVE_PROJECT, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.S, ctrlOrMeta = true)))
        assertEquals(DesktopShortcutAction.OPEN_PROJECT, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.O, ctrlOrMeta = true)))
        assertEquals(DesktopShortcutAction.TOGGLE_CHEATSHEET, DesktopKeyEventHandler.resolveAction(KeyCombo(Key.F1)))
    }

    @Test
    fun textInputFocused_suppressesBareSingleKeyShortcuts_butAllowsCtrlShortcuts() {
        assertNull(DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Spacebar), isTextInputFocused = true))
        assertNull(DesktopKeyEventHandler.resolveAction(KeyCombo(Key.S), isTextInputFocused = true))
        assertNull(DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Delete), isTextInputFocused = true))
        assertEquals(
            DesktopShortcutAction.UNDO,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Z, ctrlOrMeta = true), isTextInputFocused = true)
        )
        assertEquals(
            DesktopShortcutAction.SAVE_PROJECT,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.S, ctrlOrMeta = true), isTextInputFocused = true)
        )
    }
}
