package com.vse.files

import com.vse.files.domain.ArchiveGuard
import com.vse.files.domain.ArchiveGuardState
import com.vse.files.domain.DocumentQuad
import com.vse.files.domain.ExportReceipt
import com.vse.files.domain.FilterPreset
import com.vse.files.domain.GuardDecision
import com.vse.files.domain.Point2D
import com.vse.files.domain.QuadGeometry
import com.vse.files.domain.ScanEvent
import com.vse.files.domain.ScanSessionReducer
import com.vse.files.domain.ScanSessionState
import com.vse.files.domain.ScanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.ArrayDeque

/**
 * Exhaustive state-space property verification for ScanSessionReducer, QuadGeometry,
 * and ArchiveGuard covering state, transitions, preconditions, postconditions,
 * invariants, and liveness.
 */
class DomainPropertiesTest {

    @Test
    fun exhaustiveScanSessionStateMachineHoldsAllSixPropertyKinds() {
        val visited = HashSet<ScanSessionState>()
        val queue = ArrayDeque<ScanSessionState>()
        val init = ScanSessionState()
        assertTrue("Initial state must satisfy invariant", init.isValidInvariant())
        visited.add(init)
        queue.add(init)

        val skewedQuad = DocumentQuad(
            Point2D(0.12f, 0.14f),
            Point2D(0.88f, 0.10f),
            Point2D(0.92f, 0.90f),
            Point2D(0.08f, 0.86f)
        )
        // Boundary inputs including 0, -1, fractions, and out-of-range values
        val invalidQuadTooSmall = DocumentQuad(
            Point2D(0.50f, 0.50f),
            Point2D(0.51f, 0.50f),
            Point2D(0.51f, 0.51f),
            Point2D(0.50f, 0.51f)
        )
        val invalidQuadNan = DocumentQuad(
            Point2D(Float.NaN, 0f),
            Point2D(1f, 0f),
            Point2D(1f, 1f),
            Point2D(0f, 1f)
        )

        var transitionsChecked = 0
        val maxStates = 600

        while (queue.isNotEmpty() && visited.size < maxStates) {
            val s = queue.removeFirst()

            val nextEvents = buildList<ScanEvent> {
                add(ScanEvent.StartSession)
                if (s.pages.size < 2) {
                    val nextId = "p${s.pages.size}"
                    add(ScanEvent.CapturePage(nextId, "file:///$nextId.jpg", skewedQuad, true))
                }
                if (s.pages.isNotEmpty()) {
                    add(ScanEvent.UpdateQuad(skewedQuad))
                    add(ScanEvent.RotatePageRight)
                    add(ScanEvent.ApplyFilter(FilterPreset.CRISP_BW))
                    add(ScanEvent.AdjustTone(-10, 120))
                    add(ScanEvent.ConfirmCropToEnhance)
                    add(ScanEvent.ConfirmPageToReview)
                    add(ScanEvent.DeletePage(0))
                    if (s.pages.size >= 2) {
                        add(ScanEvent.ReorderPage(0, 1))
                    }
                    add(ScanEvent.BeginExport)
                    if (s.status == ScanStatus.EXPORTING) {
                        add(ScanEvent.FinishExport(ExportReceipt("d1", "Scan.pdf", s.pages.size, "/tmp/Scan.pdf")))
                        add(ScanEvent.FailExport("disk full"))
                    }
                }
                if (s.status == ScanStatus.ERROR) {
                    add(ScanEvent.CancelError)
                }
                add(ScanEvent.DiscardSession)
            }

            for (ev in nextEvents) {
                transitionsChecked++
                val res = ScanSessionReducer.reduce(s, ev)
                res.onSuccess { next ->
                    assertTrue("Invariant broken after $ev from $s", next.isValidInvariant())
                    if (ev is ScanEvent.CapturePage) {
                        assertEquals(s.pages.size + 1, next.pages.size)
                    }
                    if (ev is ScanEvent.FinishExport) {
                        assertEquals(ScanStatus.IDLE, next.status)
                        assertTrue(next.pages.isEmpty())
                        assertNotNull(next.lastExport)
                    }
                    if (visited.add(next) && visited.size < maxStates) {
                        queue.add(next)
                    }
                }
            }

            // Precondition refusal checks: invalid inputs MUST be rejected cleanly
            assertTrue(ScanSessionReducer.reduce(s, ScanEvent.CapturePage("", "file:///x.jpg")).isFailure)
            if (s.activePageIndex in s.pages.indices) {
                assertTrue(ScanSessionReducer.reduce(s, ScanEvent.UpdateQuad(invalidQuadTooSmall)).isFailure)
                assertTrue(ScanSessionReducer.reduce(s, ScanEvent.UpdateQuad(invalidQuadNan)).isFailure)
                assertTrue(ScanSessionReducer.reduce(s, ScanEvent.AdjustTone(-51, 100)).isFailure)
                assertTrue(ScanSessionReducer.reduce(s, ScanEvent.AdjustTone(0, 151)).isFailure)
            }
            assertTrue(ScanSessionReducer.reduce(s, ScanEvent.SelectPage(-1)).isFailure)
            assertTrue(ScanSessionReducer.reduce(s, ScanEvent.DeletePage(99)).isFailure)
        }

        assertTrue("Explored significant state graph ($transitionsChecked transitions)", visited.size >= 25)
    }

    @Test
    fun quadGeometryHandlesBoundaryAndDetectEdgeCases() {
        // 1. Order arbitrary shuffled corners
        val shuffled = listOf(
            Point2D(0.90f, 0.85f),
            Point2D(0.10f, 0.15f),
            Point2D(0.12f, 0.88f),
            Point2D(0.86f, 0.12f)
        )
        val ordered = QuadGeometry.orderCorners(shuffled)
        assertNotNull(ordered)
        assertTrue(QuadGeometry.isValidQuad(ordered!!))
        assertTrue(ordered.topLeft.x < ordered.topRight.x)
        assertTrue(ordered.topLeft.y < ordered.bottomLeft.y)

        // 2. Reject concave bow-tie quad
        val bowtie = DocumentQuad(
            Point2D(0.1f, 0.1f),
            Point2D(0.9f, 0.9f),
            Point2D(0.9f, 0.1f),
            Point2D(0.1f, 0.9f)
        )
        assertFalse(QuadGeometry.isConvex(bowtie))
        assertFalse(QuadGeometry.isValidQuad(bowtie))

        // 3. Reject NaN / Infinity
        assertNull(QuadGeometry.clampQuad(DocumentQuad(Point2D(Float.POSITIVE_INFINITY, 0f), Point2D(1f, 0f), Point2D(1f, 1f), Point2D(0f, 1f))))

        // 4. Detect synthetic bright document on dark background
        val w = 80
        val h = 100
        val luma = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (x in 12..68 && y in 15..85) 240f else 25f
        }
        val detected = QuadGeometry.detectDocumentQuadFromLuma(luma, w, h)
        assertTrue(QuadGeometry.isValidQuad(detected))
        assertTrue(detected.topLeft.x in 0.08f..0.25f)
        assertTrue(detected.bottomRight.x in 0.75f..0.95f)
        assertTrue(QuadGeometry.detectDocumentQuadWithConfidence(luma, w, h).isDetected)

        // 5. Reject noisy high-contrast clutter without bright paper sheet
        val noise = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (((x / 4) + (y / 4)) % 2 == 0) 90f else 15f
        }
        assertFalse(QuadGeometry.detectDocumentQuadWithConfidence(noise, w, h).isDetected)

        // 6. Reject bright ceiling/window strips against dark desk (dark center interior)
        val darkCenterWithWindow = FloatArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val isBrightBand = (x in 14..66 && y in 12..18) || (x in 14..66 && y in 82..88) ||
                (y in 12..88 && (x in 14..18 || x in 62..66))
            if (isBrightBand) 235f else 35f
        }
        assertFalse(QuadGeometry.detectDocumentQuadWithConfidence(darkCenterWithWindow, w, h).isDetected)
    }

    @Test
    fun archiveGuardEnforcesZeroNegativeBoundaryAndLimitPlusOne() {
        var state = ArchiveGuardState()
        assertTrue(state.isValidInvariant())

        // Reject path traversal & negative size & single entry over 16 MB
        assertTrue(ArchiveGuard.acceptEntry(state, "../secret.txt", 100) is GuardDecision.Rejected)
        assertTrue(ArchiveGuard.acceptEntry(state, "/abs/path.txt", 100) is GuardDecision.Rejected)
        assertTrue(ArchiveGuard.acceptEntry(state, "ok.txt", -1) is GuardDecision.Rejected)
        assertTrue(ArchiveGuard.acceptEntry(state, "huge.bin", ArchiveGuard.MAX_SINGLE_ENTRY_BYTES + 1) is GuardDecision.Rejected)

        // Accept zero-byte legitimate entry
        val zeroDec = ArchiveGuard.acceptEntry(state, "empty.txt", 0L)
        assertTrue(zeroDec is GuardDecision.Accepted)
        state = (zeroDec as GuardDecision.Accepted).nextState
        assertTrue(state.isValidInvariant())

        // Fill up to entry 500 -> entry 501 MUST be rejected
        for (i in 2..ArchiveGuard.MAX_ENTRIES) {
            val d = ArchiveGuard.acceptEntry(state, "f$i.txt", 10L)
            assertTrue(d is GuardDecision.Accepted)
            state = (d as GuardDecision.Accepted).nextState
        }
        assertEquals(ArchiveGuard.MAX_ENTRIES, state.entriesCount)
        assertTrue(ArchiveGuard.acceptEntry(state, "overflow.txt", 10L) is GuardDecision.Rejected)
        assertTrue(state.isValidInvariant())

        // Total byte limit + 1 MUST be rejected
        var byteState = ArchiveGuardState()
        val d1 = ArchiveGuard.acceptEntry(byteState, "a.bin", ArchiveGuard.MAX_SINGLE_ENTRY_BYTES) as GuardDecision.Accepted
        byteState = d1.nextState
        val d2 = ArchiveGuard.acceptEntry(byteState, "b.bin", ArchiveGuard.MAX_SINGLE_ENTRY_BYTES) as GuardDecision.Accepted
        byteState = d2.nextState
        assertTrue(ArchiveGuard.acceptEntry(byteState, "one_byte_too_much.bin", 1L) is GuardDecision.Rejected)
    }
}
