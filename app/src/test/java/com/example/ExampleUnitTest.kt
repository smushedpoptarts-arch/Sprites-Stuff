package com.example

import androidx.compose.ui.geometry.Offset
import com.example.ui.components.calculateGridSnap
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun gridSnapping_snapsWhenCloseToGrid() {
        val cellW = 32f
        val cellH = 32f
        val tolerance = 14f

        // Point (34, 62) is close to (32, 64) -> should snap to (32, 64)
        val input = Offset(34f, 62f)
        val snapped = calculateGridSnap(input, cellW, cellH, tolerance, snapEnabled = true)
        assertEquals(32f, snapped.x, 0.001f)
        assertEquals(64f, snapped.y, 0.001f)
    }

    @Test
    fun gridSnapping_doesNotSnapWhenBeyondTolerance() {
        val cellW = 32f
        val cellH = 32f
        val tolerance = 5f

        // Point (46, 50) is 14 px away from (32, 64) -> beyond tolerance, should stay (46, 50)
        val input = Offset(46f, 50f)
        val snapped = calculateGridSnap(input, cellW, cellH, tolerance, snapEnabled = true)
        assertEquals(46f, snapped.x, 0.001f)
        assertEquals(50f, snapped.y, 0.001f)
    }

    @Test
    fun gridSnapping_doesNothingWhenDisabled() {
        val cellW = 32f
        val cellH = 32f
        val input = Offset(33f, 63f)
        val snapped = calculateGridSnap(input, cellW, cellH, 14f, snapEnabled = false)
        assertEquals(33f, snapped.x, 0.001f)
        assertEquals(63f, snapped.y, 0.001f)
    }
}
