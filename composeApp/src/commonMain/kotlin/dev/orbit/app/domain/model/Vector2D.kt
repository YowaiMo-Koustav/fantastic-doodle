package dev.orbit.app.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Immutable 2D vector used across the orbital simulation, solver, and rendering layers.
 */
@Serializable
data class Vector2D(
    val x: Double,
    val y: Double,
) {
    operator fun plus(other: Vector2D): Vector2D = Vector2D(x + other.x, y + other.y)

    operator fun minus(other: Vector2D): Vector2D = Vector2D(x - other.x, y - other.y)

    operator fun times(scalar: Double): Vector2D = Vector2D(x * scalar, y * scalar)

    operator fun div(scalar: Double): Vector2D =
        if (scalar == 0.0) ZERO else Vector2D(x / scalar, y / scalar)

    operator fun unaryMinus(): Vector2D = Vector2D(-x, -y)

    fun magnitudeSquared(): Double = x * x + y * y

    fun magnitude(): Double = sqrt(magnitudeSquared())

    fun normalized(): Vector2D {
        val len = magnitude()
        return if (len > 1e-9) Vector2D(x / len, y / len) else ZERO
    }

    fun dot(other: Vector2D): Double = x * other.x + y * other.y

    fun cross(other: Vector2D): Double = x * other.y - y * other.x

    fun perpendicular(): Vector2D = Vector2D(-y, x)

    fun angleRadians(): Double = atan2(y, x)

    fun rotated(radians: Double): Vector2D {
        val c = cos(radians)
        val s = sin(radians)
        return Vector2D(x * c - y * s, x * s + y * c)
    }

    companion object {
        val ZERO = Vector2D(0.0, 0.0)
    }
}
