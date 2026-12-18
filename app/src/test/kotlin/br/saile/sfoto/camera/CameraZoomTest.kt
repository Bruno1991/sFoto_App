package br.saile.sfoto.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraZoomTest {

    @Test fun zoomRangeSupportRequiresValidPositiveSpread() {
        assertTrue(ZoomRange(1.0f, 8.0f).isSupported)
        assertTrue(ZoomRange(0.5f, 10.0f).isSupported)
        assertTrue(ZoomRange(1.0f, 1.1f).isSupported)
        assertTrue(ZoomRange(1.2f, 5.0f).isSupported)

        assertFalse(ZoomRange(1.0f, 1.0f).isSupported)
        assertFalse(ZoomRange(1.0f, 1.04f).isSupported)
        assertFalse(ZoomRange(1.0f, 1.05f).isSupported)
        assertFalse(ZoomRange(2.0f, 1.0f).isSupported)
        assertFalse(ZoomRange(0f, 4.0f).isSupported)
        assertFalse(ZoomRange(-1.0f, 4.0f).isSupported)
        assertFalse(ZoomRange(Float.NaN, 4.0f).isSupported)
        assertFalse(ZoomRange(1.0f, Float.NaN).isSupported)
        assertFalse(ZoomRange(Float.POSITIVE_INFINITY, 4.0f).isSupported)
        assertFalse(ZoomRange(1.0f, Float.POSITIVE_INFINITY).isSupported)
        assertFalse(ZoomRange(Float.NEGATIVE_INFINITY, 4.0f).isSupported)
        assertFalse(ZoomRange(1.0f, Float.NEGATIVE_INFINITY).isSupported)
    }

    @Test fun zoomRangeClampHandlesBoundsAndInvalidValues() {
        val wide = ZoomRange(0.5f, 8.0f)
        assertEquals(2.5f, wide.clamp(2.5f), 0.0001f)
        assertEquals(0.5f, wide.clamp(0.2f), 0.0001f)
        assertEquals(0.5f, wide.clamp(0f), 0.0001f)
        assertEquals(0.5f, wide.clamp(-3.0f), 0.0001f)
        assertEquals(8.0f, wide.clamp(12.0f), 0.0001f)
        assertEquals(1.0f, wide.clamp(Float.NaN), 0.0001f)
        assertEquals(1.0f, wide.clamp(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(1.0f, wide.clamp(Float.NEGATIVE_INFINITY), 0.0001f)

        val teleOnly = ZoomRange(1.2f, 5.0f)
        assertEquals(1.2f, teleOnly.clamp(Float.NaN), 0.0001f)
        assertEquals(1.2f, teleOnly.clamp(1.0f), 0.0001f)

        val fixed = ZoomRange(1.0f, 1.0f)
        assertEquals(1.0f, fixed.clamp(3.0f), 0.0001f)
        assertEquals(1.0f, fixed.clamp(0.4f), 0.0001f)

        assertEquals(1.0f, ZoomRange(3.0f, 1.0f).clamp(2.0f), 0.0001f)
        assertEquals(1.0f, ZoomRange(Float.NaN, 4.0f).clamp(2.0f), 0.0001f)
        assertEquals(1.0f, ZoomRange(1.0f, Float.POSITIVE_INFINITY).clamp(2.0f), 0.0001f)
        assertEquals(1.0f, ZoomRange(Float.NEGATIVE_INFINITY, 4.0f).clamp(2.0f), 0.0001f)
    }

    @Test fun fromCameraValuesSanitizesInvalidAndInvertedBounds() {
        assertEquals(ZoomRange(0.6f, 10.0f), ZoomRules.fromCameraValues(0.6f, 10.0f))
        assertEquals(ZoomRange(0.1f, 5.0f), ZoomRules.fromCameraValues(ZoomRules.MIN_VALID_RATIO, 5.0f))
        assertEquals(ZoomRange(1.0f, 1.0f), ZoomRules.fromCameraValues(1.0f, 1.0f))

        assertEquals(ZoomRange(1.0f, 4.0f), ZoomRules.fromCameraValues(0.05f, 4.0f))
        assertEquals(ZoomRange(1.0f, 4.0f), ZoomRules.fromCameraValues(0f, 4.0f))
        assertEquals(ZoomRange(1.0f, 4.0f), ZoomRules.fromCameraValues(-2.0f, 4.0f))
        assertEquals(ZoomRange(1.0f, 4.0f), ZoomRules.fromCameraValues(Float.NaN, 4.0f))
        assertEquals(ZoomRange(1.0f, 4.0f), ZoomRules.fromCameraValues(Float.POSITIVE_INFINITY, 4.0f))
        assertEquals(ZoomRange(1.0f, 4.0f), ZoomRules.fromCameraValues(Float.NEGATIVE_INFINITY, 4.0f))

        assertEquals(ZoomRange(2.0f, 2.0f), ZoomRules.fromCameraValues(2.0f, 1.0f))
        assertEquals(ZoomRange(1.0f, 1.0f), ZoomRules.fromCameraValues(0f, 0.5f))
        assertEquals(ZoomRange(0.6f, 0.6f), ZoomRules.fromCameraValues(0.6f, Float.NaN))
        assertEquals(ZoomRange(0.6f, 0.6f), ZoomRules.fromCameraValues(0.6f, Float.POSITIVE_INFINITY))
        assertEquals(ZoomRange(1.0f, 1.0f), ZoomRules.fromCameraValues(Float.NaN, Float.NaN))
    }

    @Test fun applyPinchScalesClampsAndHandlesInvalidInputs() {
        val range = ZoomRange(0.5f, 8.0f)

        assertEquals(1.5f, ZoomRules.applyPinch(1.0f, 1.5f, range), 0.0001f)
        assertEquals(1.5f, ZoomRules.applyPinch(3.0f, 0.5f, range), 0.0001f)
        assertEquals(8.0f, ZoomRules.applyPinch(6.0f, 2.0f, range), 0.0001f)
        assertEquals(0.5f, ZoomRules.applyPinch(0.6f, 0.5f, range), 0.0001f)

        assertEquals(2.3f, ZoomRules.applyPinch(2.3f, Float.NaN, range), 0.0001f)
        assertEquals(2.3f, ZoomRules.applyPinch(2.3f, Float.POSITIVE_INFINITY, range), 0.0001f)
        assertEquals(2.3f, ZoomRules.applyPinch(2.3f, Float.NEGATIVE_INFINITY, range), 0.0001f)
        assertEquals(2.3f, ZoomRules.applyPinch(2.3f, 0f, range), 0.0001f)
        assertEquals(2.3f, ZoomRules.applyPinch(2.3f, -1.5f, range), 0.0001f)

        assertEquals(1.5f, ZoomRules.applyPinch(Float.NaN, 1.5f, range), 0.0001f)
        assertEquals(1.5f, ZoomRules.applyPinch(Float.POSITIVE_INFINITY, 1.5f, range), 0.0001f)
        assertEquals(1.5f, ZoomRules.applyPinch(0f, 1.5f, range), 0.0001f)
        assertEquals(1.5f, ZoomRules.applyPinch(-2.0f, 1.5f, range), 0.0001f)
        assertEquals(1.0f, ZoomRules.applyPinch(Float.NaN, Float.NaN, range), 0.0001f)
    }

    @Test fun resolveZoomOnRebindResetsOnLensChangeAndPreservesOtherwise() {
        assertEquals(1.0f, ZoomRules.resolveZoomOnRebind(3.5f, lensChanged = true, ZoomRange(0.6f, 10.0f)), 0.0001f)
        assertEquals(1.0f, ZoomRules.resolveZoomOnRebind(2.0f, lensChanged = true, ZoomRange(1.0f, 4.0f)), 0.0001f)
        assertEquals(1.2f, ZoomRules.resolveZoomOnRebind(3.0f, lensChanged = true, ZoomRange(1.2f, 5.0f)), 0.0001f)
        assertEquals(0.8f, ZoomRules.resolveZoomOnRebind(0.6f, lensChanged = true, ZoomRange(0.5f, 0.8f)), 0.0001f)

        assertEquals(2.5f, ZoomRules.resolveZoomOnRebind(2.5f, lensChanged = false, ZoomRange(0.5f, 8.0f)), 0.0001f)
        assertEquals(4.0f, ZoomRules.resolveZoomOnRebind(8.0f, lensChanged = false, ZoomRange(1.0f, 4.0f)), 0.0001f)
        assertEquals(1.0f, ZoomRules.resolveZoomOnRebind(0.6f, lensChanged = false, ZoomRange(1.0f, 6.0f)), 0.0001f)
        assertEquals(1.2f, ZoomRules.resolveZoomOnRebind(Float.NaN, lensChanged = false, ZoomRange(1.2f, 5.0f)), 0.0001f)
    }
}
