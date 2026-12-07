package com.lumacut.desktop

import androidx.compose.ui.input.key.Key
import com.lumacut.desktop.input.DesktopKeyEventHandler
import com.lumacut.desktop.input.DesktopShortcutAction
import com.lumacut.desktop.input.KeyCombo
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopInspectorTab
import com.lumacut.desktop.state.DesktopScreenMode
import com.lumacut.shared.SharedWorkspacePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DesktopWorkspaceSwitcherTest {

    @Test
    fun switchWorkspace_togglesAllSevenPagesWithoutReinitializingCoreEngine() {
        val controller = DesktopEditorController()
        try {
            controller.createNewProject("Workspace Switcher Test")
            val initialEngineSession = controller.uiState.value.engineSessionId
            assertNotEquals("", initialEngineSession)
            assertEquals(SharedWorkspacePage.EDIT, controller.uiState.value.activeWorkspace)

            val expectedTabs = mapOf(
                SharedWorkspacePage.MEDIA to DesktopInspectorTab.BRAND,
                SharedWorkspacePage.CUT to DesktopInspectorTab.CLIP,
                SharedWorkspacePage.EDIT to DesktopInspectorTab.CLIP,
                SharedWorkspacePage.FUSION to DesktopInspectorTab.PRO_FX,
                SharedWorkspacePage.COLOR to DesktopInspectorTab.COLOR,
                SharedWorkspacePage.FAIRLIGHT to DesktopInspectorTab.AUDIO,
                SharedWorkspacePage.DELIVER to DesktopInspectorTab.EXPORT
            )

            SharedWorkspacePage.ordered.forEach { page ->
                controller.switchWorkspace(page)
                val state = controller.uiState.value
                assertEquals(DesktopScreenMode.STUDIO_WORKSPACE, state.activeScreen)
                assertEquals(page, state.activeWorkspace)
                assertEquals(
                    "Core engine session must never re-initialize when switching to ${page.label}",
                    initialEngineSession,
                    state.engineSessionId
                )
                assertEquals("Workspace Switcher Test", state.timeline.projectTitle)
                assertEquals(expectedTabs[page], state.activeInspector)
            }
        } finally {
            controller.dispose()
        }
    }

    @Test
    fun keyboardShortcuts_mapShift2Through8AndAlt1Through7ToAllSevenWorkspaces() {
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_MEDIA,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Two, shift = true))
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_CUT,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Three, shift = true))
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_EDIT,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Four, shift = true))
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_FUSION,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Five, shift = true))
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_COLOR,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Six, shift = true))
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_FAIRLIGHT,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Seven, shift = true))
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_DELIVER,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Eight, shift = true))
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_FUSION,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Four, alt = true), isTextInputFocused = true)
        )
        assertEquals(
            DesktopShortcutAction.SWITCH_WORKSPACE_DELIVER,
            DesktopKeyEventHandler.resolveAction(KeyCombo(Key.Seven, alt = true), isTextInputFocused = true)
        )
    }
}
