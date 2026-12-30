package com.ag.sampleadsfirstflow.effect

import com.ag.sampleadsfirstflow.effect.tracking.Finger
import com.ag.sampleadsfirstflow.effect.tracking.HandPose
import com.ag.sampleadsfirstflow.effect.tracking.Vec2

/** Builds an upright hand whose wrist-to-knuckle size is 0.1. */
fun hand(
    x: Float = 0.3f,
    y: Float = 0.6f,
    extended: Set<Finger> = Finger.entries.toSet(),
    tips: Map<Finger, Vec2> = emptyMap(),
): HandPose {
    val points = MutableList(HandPose.LANDMARK_COUNT) { Vec2(x, y) }
    points[1] = Vec2(x - 0.03f, y - 0.02f)
    points[2] = Vec2(x - 0.05f, y - 0.04f)
    points[3] = Vec2(x - 0.065f, y - 0.06f)
    points[4] = if (Finger.THUMB in extended) Vec2(x - 0.1f, y - 0.09f) else Vec2(x - 0.02f, y - 0.07f)
    listOf(Finger.INDEX, Finger.MIDDLE, Finger.RING, Finger.PINKY).forEachIndexed { i, finger ->
        val column = x + (i - 1) * 0.03f
        points[finger.tip - 3] = Vec2(column, y - 0.1f)
        points[finger.tip - 2] = Vec2(column, y - 0.14f)
        points[finger.tip - 1] = Vec2(column, y - 0.17f)
        points[finger.tip] = if (finger in extended) Vec2(column, y - 0.2f) else Vec2(column, y - 0.08f)
    }
    tips.forEach { (finger, point) -> points[finger.tip] = point }
    return HandPose(points)
}
