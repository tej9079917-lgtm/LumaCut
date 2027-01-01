package com.example

import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.TimelineDocument
import com.example.model.TransitionEasing
import com.example.model.TransitionSpec
import com.example.model.TransitionType
import com.example.model.TransitionVisualEvaluator
import com.example.model.clampTransitionDurationMs
import com.example.model.resolveOpeningTransition
import com.example.model.resolveSeamTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitionResolverTest {

    private fun clip(
        id: String,
        durationMs: Long = 4000L,
        outgoing: TransitionSpec = TransitionSpec(),
        incoming: TransitionSpec = TransitionSpec()
    ): MainClip = MainClip(
        id = id,
        uri = "content://media/$id",
        displayName = "Clip $id",
        mediaType = MainMediaType.VIDEO,
        sourceDurationMs = durationMs,
        trimStartMs = 0L,
        trimEndMs = durationMs,
        transitionToNext = outgoing,
        incomingTransition = incoming
    )

    @Test
    fun easingCurvesRespectBoundariesAndDistinctShapes() {
        for (easing in TransitionEasing.entries) {
            assertEquals("start=0 for $easing", 0f, easing.evaluate(0f), 0.001f)
            assertEquals("end=1 for $easing", 1f, easing.evaluate(1f), 0.001f)
        }
        assertEquals(0.5f, TransitionEasing.LINEAR.evaluate(0.5f), 0.001f)
        assertTrue(TransitionEasing.EASE_IN.evaluate(0.5f) < TransitionEasing.LINEAR.evaluate(0.5f))
        assertTrue(TransitionEasing.EASE_OUT.evaluate(0.5f) > TransitionEasing.LINEAR.evaluate(0.5f))
        assertTrue(TransitionEasing.OVERSHOOT.evaluate(0.8f) > 1f)
    }

    @Test
    fun clampDurationPreventsShortClipOverlapAndSkipsTinyClips() {
        assertEquals(0L, clampTransitionDurationMs(600L, 180L, 4000L))
        assertEquals(450L, clampTransitionDurationMs(1200L, 1000L, 4000L))
        assertEquals(600L, clampTransitionDurationMs(600L, 4000L, 4000L))
    }

    @Test
    fun incomingOverrideTakesPrecedenceOverOutgoingTransition() {
        val a = clip(
            "a",
            outgoing = TransitionSpec(TransitionType.CROSSFADE, 600L, TransitionEasing.LINEAR)
        )
        val b = clip(
            "b",
            incoming = TransitionSpec(TransitionType.WIPE_LEFT, 800L, TransitionEasing.EASE_OUT)
        )
        val resolved = resolveSeamTransition(a, b)
        assertNotNull(resolved)
        assertTrue(resolved!!.fromIncomingOverride)
        assertEquals(TransitionType.WIPE_LEFT, resolved.spec.type)
        assertEquals(800L, resolved.clampedDurationMs)
        assertEquals(TransitionEasing.EASE_OUT, resolved.spec.easing)
    }

    @Test
    fun fallsBackToOutgoingWhenNoIncomingOverrideSet() {
        val a = clip(
            "a",
            outgoing = TransitionSpec(TransitionType.SLIDE_LEFT, 700L, TransitionEasing.EASE_IN)
        )
        val b = clip("b")
        val resolved = resolveSeamTransition(a, b)
        assertNotNull(resolved)
        assertFalse(resolved!!.fromIncomingOverride)
        assertEquals(TransitionType.SLIDE_LEFT, resolved.spec.type)
        assertEquals(TransitionEasing.EASE_IN, resolved.spec.easing)
    }

    @Test
    fun openingTransitionResolvesAndAnimatesOnFirstClip() {
        val first = clip(
            "c0",
            durationMs = 3000L,
            incoming = TransitionSpec(TransitionType.DIP_TO_BLACK, 1000L, TransitionEasing.EASE_OUT)
        )
        val second = clip("c1", durationMs = 3000L)
        val doc = TimelineDocument(mainClips = listOf(first, second))

        val opening = resolveOpeningTransition(first)
        assertNotNull(opening)
        assertEquals(1000L, opening!!.clampedDurationMs)

        val winStart = doc.activeTransitionAt(0L)
        assertNotNull(winStart)
        assertTrue(winStart!!.isOpening)
        assertNull(winStart.fromClip)
        assertEquals(0f, winStart.progress, 0.001f)

        val winMid = doc.activeTransitionAt(500L)
        assertNotNull(winMid)
        assertEquals(0.5f, winMid!!.progress, 0.001f)
        assertTrue(winMid.easedProgress > 0.5f) // EASE_OUT accelerates early

        val visualStart = TransitionVisualEvaluator.evaluate(
            type = winStart.transition.type,
            rawProgress = winStart.progress,
            easing = winStart.transition.easing,
            isOpening = true
        )
        assertEquals(1f, visualStart.dipBlackAlpha, 0.001f)
    }

    @Test
    fun activeTransitionAtUsesEasedSeamWindow() {
        val a = clip(
            "a",
            durationMs = 4000L,
            outgoing = TransitionSpec(TransitionType.CROSSFADE, 1000L, TransitionEasing.EASE_IN)
        )
        val b = clip("b", durationMs = 4000L)
        val doc = TimelineDocument(mainClips = listOf(a, b))

        // Seam at 4000ms, window 3500..4500ms
        assertNull(doc.activeTransitionAt(3200L))
        val win = doc.activeTransitionAt(3750L)
        assertNotNull(win)
        assertFalse(win!!.isOpening)
        assertEquals(0.25f, win.progress, 0.001f)
        assertTrue(win.easedProgress < win.progress) // EASE_IN stays low early
    }
}
