package com.isycat.compose.ditto

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sin
import kotlin.math.sqrt

/** A point of a model, or a way through it, in the model's own units. */
@Immutable
public data class Vec3(public val x: Double, public val y: Double, public val z: Double) {
    public operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)
    public operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)
    public operator fun times(by: Double): Vec3 = Vec3(x * by, y * by, z * by)
    public operator fun unaryMinus(): Vec3 = Vec3(-x, -y, -z)
    public infix fun dot(other: Vec3): Double = x * other.x + y * other.y + z * other.z
    public infix fun cross(other: Vec3): Vec3 = Vec3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)
    public val length: Double get() = sqrt(this dot this)

    /** One long; nought stays nought. */
    public val unit: Vec3 get() = length.let { if (it == 0.0) this else this * (1 / it) }

    /** The axis it lies flattest across. */
    internal val leastAxis: Vec3 get() = XYZ.minBy { abs(it dot this) }

    public companion object {
        public val Zero: Vec3 = Vec3(0.0, 0.0, 0.0)
        public val X: Vec3 = Vec3(1.0, 0.0, 0.0)
        public val Y: Vec3 = Vec3(0.0, 1.0, 0.0)
        public val Z: Vec3 = Vec3(0.0, 0.0, 1.0)
        public val XYZ: List<Vec3> = listOf(X, Y, Z)
    }
}

/** A line of sight: where it starts and which way it goes. */
public class Ray(public val from: Vec3, public val way: Vec3)

/** Which way a view is turned: the way it looks, what is right on the screen and what is up, square to each other. */
@Immutable
public class Turn(public val facing: Vec3, public val right: Vec3) {
    public val up: Vec3 = right cross facing

    /** The turn a [share] of the way to [other], the short way round: what a view passes through as it turns there. */
    public fun towards(other: Turn, share: Double): Turn {
        val from = turning(this)
        val to = turning(other).let { to -> if (from.zip(to) { a, b -> a * b }.sum() < 0) to.map { -it } else to }
        val apart = acos(from.zip(to) { a, b -> a * b }.sum().coerceIn(-1.0, 1.0))
        // Too near to have a way round: straight across is the same.
        val (a, b) = if (apart < 1e-6) 1 - share to share else sin((1 - share) * apart) / sin(apart) to sin(share * apart) / sin(apart)
        return of(from.zip(to) { p, q -> p * a + q * b })
    }

    public companion object {
        /** Looking [facing], with [up] of the model up on the screen; seen along [up], with [ahead] up instead. */
        public fun looking(facing: Vec3, up: Vec3 = Vec3.Z, ahead: Vec3 = Vec3.Y): Turn {
            val way = facing.unit
            val along = way cross up
            return Turn(way, (if (along.length < 1e-6) way cross ahead else along).unit)
        }

        /** As a quaternion, w first, of the rotation taking X, Y and Z to right, up and back. */
        private fun turning(turn: Turn): List<Double> {
            val (r, u, b) = Triple(turn.right, turn.up, -turn.facing)
            val quarters = listOf(1 + r.x + u.y + b.z, 1 + r.x - u.y - b.z, 1 - r.x + u.y - b.z, 1 - r.x - u.y + b.z)
            val most = quarters.indices.maxBy { quarters[it] }
            val s = sqrt(quarters[most]) * 2
            return when (most) {
                0 -> listOf(s / 4, (u.z - b.y) / s, (b.x - r.z) / s, (r.y - u.x) / s)
                1 -> listOf((u.z - b.y) / s, s / 4, (u.x + r.y) / s, (b.x + r.z) / s)
                2 -> listOf((b.x - r.z) / s, (u.x + r.y) / s, s / 4, (b.y + u.z) / s)
                else -> listOf((r.y - u.x) / s, (b.x + r.z) / s, (b.y + u.z) / s, s / 4)
            }
        }

        private fun of(quaternion: List<Double>): Turn {
            val size = sqrt(quaternion.sumOf { it * it })
            val (w, x, y, z) = quaternion.map { it / size }
            return Turn(
                facing = -Vec3(2 * (x * z + w * y), 2 * (y * z - w * x), 1 - 2 * (x * x + y * y)),
                right = Vec3(1 - 2 * (y * y + z * z), 2 * (x * y + w * z), 2 * (x * z - w * y)),
            )
        }
    }
}

/** How a view shows its model: a program's own camera, as the handles and the sizes drawn over the view ask of it. */
public interface Sight {
    public val turn: Turn

    /** Where [point] is on the view, in pixels; null behind the eye. */
    public fun at(point: Vec3): Offset?

    /** What the view looks along at [pixel]. */
    public fun ray(pixel: Offset): Ray

    /** The way from [point] back to the eye. */
    public fun towards(point: Vec3): Vec3 = at(point)?.let { -ray(it).way.unit } ?: -turn.facing
}

/** A view without perspective: [middle] of the model at [centre] of the view, [scale] pixels to a unit. */
public class ParallelSight(override val turn: Turn, private val centre: Offset, private val scale: Double, private val middle: Vec3 = Vec3.Zero) : Sight {
    override fun at(point: Vec3): Offset = (point - middle).let { centre + Offset((it dot turn.right).toFloat(), -(it dot turn.up).toFloat()) * scale.toFloat() }
    override fun ray(pixel: Offset): Ray = ((pixel - centre) / scale.toFloat()).let { Ray(middle + turn.right * it.x.toDouble() - turn.up * it.y.toDouble(), turn.facing) }
}

/** Where [ray] meets the plane through [on] square to [normal]; null where it runs along it. */
internal fun meets(ray: Ray, on: Vec3, normal: Vec3): Vec3? {
    val into = ray.way dot normal
    return if (abs(into) < 1e-6) null else ray.from + ray.way * (((on - ray.from) dot normal) / into)
}

/** How far along [way], one long, from [on] it is nearest to [ray]; null where the two run alike. */
internal fun nearest(ray: Ray, on: Vec3, way: Vec3): Double? {
    val sight = ray.way.unit
    val alike = sight dot way
    val apart = 1 - alike * alike
    if (apart < 1e-6) return null
    val between = on - ray.from
    return (alike * (sight dot between) - (way dot between)) / apart
}
