package com.heracles.coach.core.angles

import com.heracles.coach.core.model.Landmark
import kotlin.math.acos
import kotlin.math.sqrt

/** MediaPipe Pose 33-landmark indices used by the geometry engine. */
object LandmarkIndex {
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28

    val NAMED = mapOf(
        "left_shoulder" to LEFT_SHOULDER,
        "right_shoulder" to RIGHT_SHOULDER,
        "left_elbow" to LEFT_ELBOW,
        "right_elbow" to RIGHT_ELBOW,
        "left_wrist" to LEFT_WRIST,
        "right_wrist" to RIGHT_WRIST,
        "left_hip" to LEFT_HIP,
        "right_hip" to RIGHT_HIP,
        "left_knee" to LEFT_KNEE,
        "right_knee" to RIGHT_KNEE,
        "left_ankle" to LEFT_ANKLE,
        "right_ankle" to RIGHT_ANKLE,
    )
}

/** Plain 3D point used by the pure angle math (unconstrained by [0, 1] normalization). */
data class Point3(val x: Double, val y: Double, val z: Double = 0.0)

internal fun Landmark.toPoint3(useZ: Boolean = false): Point3 =
    Point3(x.toDouble(), y.toDouble(), if (useZ) z.toDouble() else 0.0)

/** Angle at `b` formed by `a -> b -> c` in degrees, in [0, 180]; 0 for degenerate vectors. */
fun angleDegrees(a: Point3, b: Point3, c: Point3): Double {
    val bax = a.x - b.x
    val bay = a.y - b.y
    val baz = a.z - b.z
    val bcx = c.x - b.x
    val bcy = c.y - b.y
    val bcz = c.z - b.z
    val dot = bax * bcx + bay * bcy + baz * bcz
    val na = sqrt(bax * bax + bay * bay + baz * baz)
    val nb = sqrt(bcx * bcx + bcy * bcy + bcz * bcz)
    if (na == 0.0 || nb == 0.0) return 0.0
    val cosine = (dot / (na * nb)).coerceIn(-1.0, 1.0)
    return Math.toDegrees(acos(cosine))
}

/** Angle between three normalized landmarks. `useZ` is off by default for phase switching. */
fun angleDegrees(a: Landmark, b: Landmark, c: Landmark, useZ: Boolean = false): Double =
    angleDegrees(a.toPoint3(useZ), b.toPoint3(useZ), c.toPoint3(useZ))

/** Torso lean from vertical in degrees: 0 upright, ~30 forward. */
fun torsoLeanDeg(points: List<Point3>): Double? {
    if (points.size < 29) return null
    val ls = points[LandmarkIndex.LEFT_SHOULDER]
    val rs = points[LandmarkIndex.RIGHT_SHOULDER]
    val lh = points[LandmarkIndex.LEFT_HIP]
    val rh = points[LandmarkIndex.RIGHT_HIP]
    val sx = (ls.x + rs.x) / 2
    val sy = (ls.y + rs.y) / 2
    val hx = (lh.x + rh.x) / 2
    val hy = (lh.y + rh.y) / 2
    val dx = hx - sx
    val dy = hy - sy
    val mag = sqrt(dx * dx + dy * dy)
    if (mag == 0.0) return 0.0
    return Math.toDegrees(acos((dy / mag).coerceIn(-1.0, 1.0)))
}

fun torsoLeanDeg(landmarks: List<Landmark>, useZ: Boolean = false): Double? =
    torsoLeanDeg(landmarks.map { it.toPoint3(useZ) })

/**
 * Compute named joint angles for both sides from 33 3D points.
 * Unconstrained version for synthetic angle fixtures.
 */
fun jointAngles(points: List<Point3>): Map<String, Double> {
    if (points.size < 29) return emptyMap()
    val idx = LandmarkIndex.NAMED
    fun p(name: String): Point3 = points[idx.getValue(name)]
    fun a(first: String, mid: String, last: String): Double = angleDegrees(p(first), p(mid), p(last))

    val result = LinkedHashMap<String, Double>()
    for (side in listOf("left", "right")) {
        result["${side}_knee"] = a("${side}_hip", "${side}_knee", "${side}_ankle")
        result["${side}_hip"] = a("${side}_shoulder", "${side}_hip", "${side}_knee")
    }
    result["knee"] = (result.getValue("left_knee") + result.getValue("right_knee")) / 2
    result["hip"] = (result.getValue("left_hip") + result.getValue("right_hip")) / 2
    for (side in listOf("left", "right")) {
        result["${side}_elbow"] = a("${side}_shoulder", "${side}_elbow", "${side}_wrist")
        result["${side}_body_line"] = a("${side}_shoulder", "${side}_hip", "${side}_ankle")
    }
    result["elbow"] = (result.getValue("left_elbow") + result.getValue("right_elbow")) / 2
    result["body_line"] = (result.getValue("left_body_line") + result.getValue("right_body_line")) / 2
    result["shoulder_x"] = (p("left_shoulder").x + p("right_shoulder").x) / 2
    result["hip_x"] = (p("left_hip").x + p("right_hip").x) / 2
    result["shoulder_y"] = (p("left_shoulder").y + p("right_shoulder").y) / 2
    result["hip_y"] = (p("left_hip").y + p("right_hip").y) / 2
    result["elbow_x"] = (p("left_elbow").x + p("right_elbow").x) / 2
    result["nose_y"] = points[0].y
    result["ankle_y"] = (points[LandmarkIndex.LEFT_ANKLE].y + points[LandmarkIndex.RIGHT_ANKLE].y) / 2
    torsoLeanDeg(points)?.let { result["torso_lean_deg"] = it }
    return result
}

/** Compute named joint angles from 33 normalized landmarks. Ported from Heracles `angles.py`. */
fun jointAngles(landmarks: List<Landmark>, useZ: Boolean = false): Map<String, Double> =
    jointAngles(landmarks.map { it.toPoint3(useZ) })

/** Exponential moving average per named angle, to reject landmark jitter. */
class AngleSmoother(alpha: Double = 0.4) {
    val alpha: Double = alpha

    init {
        require(alpha > 0.0 && alpha <= 1.0) { "alpha must be in (0, 1]" }
    }

    private val values = HashMap<String, Double>()

    fun update(name: String, value: Double): Double {
        val previous = values[name]
        val smoothed = if (previous == null) value else alpha * value + (1 - alpha) * previous
        values[name] = smoothed
        return smoothed
    }

    fun get(name: String): Double? = values[name]

    fun reset() = values.clear()
}

/** Small rolling window used for standing/torso baselines. */
class AngleWindow(size: Int = 30) {
    private val items = ArrayDeque<Double>()
    private val maxSize = maxOf(1, size)

    fun append(value: Double) {
        if (items.size == maxSize) items.removeFirst()
        items.addLast(value)
    }

    fun median(): Double? {
        if (items.isEmpty()) return null
        val ordered = items.sorted()
        val mid = ordered.size / 2
        return if (ordered.size % 2 == 1) ordered[mid] else (ordered[mid - 1] + ordered[mid]) / 2
    }

    fun clear() = items.clear()

    fun size(): Int = items.size
}
