// SPDX-License-Identifier: GPL-2.0-or-later

package org.dolphinemu.dolphinemu.features.input.model

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Converts touch/mouse absolute positions and gamepad/motion relative deltas into
 * normalized IR-pointer coordinates.
 *
 * Coordinates are normalized to [0, 1] inside the actual emulation viewport.
 * This class deliberately does not call JNI: the resulting coordinates must be
 * connected to the exact emulated-Wii-Remote IR API in the native revision.
 *
 * Keep instances on the emulation UI thread.
 */
internal class UmbrellaAimMapper(
    private val config: Config = Config()
) {
    data class Point(val x: Float, val y: Float)

    data class Config(
        val invertX: Boolean = false,
        val invertY: Boolean = false,
        val stickDeadZone: Float = 0.16f,
        val relativeSpeed: Float = 1.15f,
        val smoothing: Float = 0.12f
    ) {
        init {
            require(stickDeadZone in 0f..0.95f)
            require(relativeSpeed > 0f)
            require(smoothing in 0f..1f)
        }
    }

    private var current = Point(0.5f, 0.5f)
    private var initialized = false

    fun current(): Point = current

    /** Set pointer from touch or mouse coordinates local to the game viewport. */
    fun setAbsolute(x: Float, y: Float, viewportWidth: Float, viewportHeight: Float): Point {
        require(viewportWidth > 0f && viewportHeight > 0f)
        if (!x.isFinite() || !y.isFinite()) return current

        val target = Point(
            normalize(x / viewportWidth, config.invertX),
            normalize(y / viewportHeight, config.invertY)
        )
        return applyTarget(target)
    }

    /**
     * Move pointer from a right stick or motion delta.
     * dx/dy are signed values in [-1, 1]; deltaSeconds is elapsed frame time.
     */
    fun moveRelative(dx: Float, dy: Float, deltaSeconds: Float): Point {
        if (!dx.isFinite() || !dy.isFinite() || !deltaSeconds.isFinite()) return current

        val safeDt = deltaSeconds.coerceIn(0f, 0.05f)
        val magnitude = hypot(dx, dy)
        if (magnitude <= config.stickDeadZone || safeDt == 0f) return current

        val scaledMagnitude = ((magnitude - config.stickDeadZone) /
            (1f - config.stickDeadZone)).coerceIn(0f, 1f)
        val scale = scaledMagnitude / max(magnitude, 0.0001f)
        val signedX = dx * scale * if (config.invertX) -1f else 1f
        val signedY = dy * scale * if (config.invertY) -1f else 1f

        return applyTarget(
            Point(
                (current.x + signedX * config.relativeSpeed * safeDt).coerceIn(0f, 1f),
                (current.y + signedY * config.relativeSpeed * safeDt).coerceIn(0f, 1f)
            )
        )
    }

    /** Recenter pointer, for example when the player taps a dedicated recenter control. */
    fun recenter(): Point {
        current = Point(0.5f, 0.5f)
        initialized = true
        return current
    }

    private fun applyTarget(target: Point): Point {
        if (!initialized || config.smoothing == 0f) {
            current = target
            initialized = true
            return current
        }

        val alpha = 1f - config.smoothing
        current = Point(
            lerp(current.x, target.x, alpha).coerceIn(0f, 1f),
            lerp(current.y, target.y, alpha).coerceIn(0f, 1f)
        )
        return current
    }

    private fun normalize(value: Float, invert: Boolean): Float {
        val clamped = min(1f, max(0f, value))
        return if (invert) 1f - clamped else clamped
    }

    private fun lerp(start: Float, end: Float, amount: Float): Float =
        start + (end - start) * amount
}
