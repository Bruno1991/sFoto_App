package br.saile.sfoto.camera

/** Intervalo de zoom suportado pela câmera atual. */
data class ZoomRange(val minZoomRatio: Float, val maxZoomRatio: Float) {
    val isSupported: Boolean
        get() = minZoomRatio.isFinite() && maxZoomRatio.isFinite() &&
            minZoomRatio > 0f && maxZoomRatio > minZoomRatio + 0.05f

    fun clamp(ratio: Float): Float {
        if (!minZoomRatio.isFinite() || !maxZoomRatio.isFinite() || maxZoomRatio < minZoomRatio) return 1f
        val safe = if (ratio.isFinite()) ratio else 1f
        return safe.coerceIn(minZoomRatio, maxZoomRatio)
    }
}

/** Regras puras (testáveis na JVM) de cálculo e preservação de zoom por pinça do sFoto. */
object ZoomRules {
    const val MIN_VALID_RATIO = 0.1f

    fun fromCameraValues(minRatio: Float, maxRatio: Float): ZoomRange {
        val min = if (minRatio.isFinite() && minRatio >= MIN_VALID_RATIO) minRatio else 1f
        val max = if (maxRatio.isFinite() && maxRatio >= min) maxRatio else min
        return ZoomRange(min, max)
    }

    fun applyPinch(currentRatio: Float, gestureZoom: Float, range: ZoomRange): Float {
        if (!gestureZoom.isFinite() || gestureZoom <= 0f) return range.clamp(currentRatio)
        val base = if (currentRatio.isFinite() && currentRatio > 0f) currentRatio else 1f
        return range.clamp(base * gestureZoom)
    }

    fun resolveZoomOnRebind(previousRatio: Float, lensChanged: Boolean, newRange: ZoomRange): Float =
        if (lensChanged) newRange.clamp(1f) else newRange.clamp(previousRatio)
}
