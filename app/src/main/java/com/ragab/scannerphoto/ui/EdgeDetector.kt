package com.ragab.scannerphoto.ui

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Finds the page (or card) in a photo. Pure Kotlin over a plain ARGB buffer, so a JVM unit
 * test can run it on a PNG without an emulator.
 *
 * It is deliberately conservative: when the best candidate is not a sane convex quadrilateral,
 * or is too small, or its shape does not match the tool, it returns null and the caller keeps
 * the full-frame quad. A wrong confident crop is worse than no crop.
 */
object EdgeDetector {

    private const val MAX_SIDE = 360
    private const val MIN_AREA_FRACTION = 0.15f
    private const val MAX_AREA_FRACTION = 0.995f
    private const val MIN_ANGLE = 55f
    private const val MAX_ANGLE = 125f
    private const val MIN_CONTRAST = 6f
    private const val MIN_EDGE_STRENGTH = 15f
    private const val MIN_SAMPLE_STRENGTH = 6f
    // Measured on the fixtures: accepted cases sit at 0.55 and above, the blank wall at 0.00.
    private const val MIN_SIDE_COVERAGE = 0.45f
    // Busiest accepted case 0.23 (the card), emptiest rejected 0.38 (the book cover).
    private const val MAX_INTERIOR_BUSY = 0.30f
    private const val MIN_CORNER_STRENGTH = 10f
    // perspective changes the apparent ratio: a card at 30 degrees reads anywhere from ~1.35 to ~1.85
    private const val ASPECT_LOG_TOLERANCE = 0.36f

    /** Everything the detector measured, and the first gate that refused the candidate. */
    data class Analysis(
        val quad: FloatArray?,
        val spread: Float,
        val blobFraction: Float,
        val area: Float,
        val convex: Boolean,
        val anglesSane: Boolean,
        val edgeMean: Float,
        val coverage: Float,
        val cornersOnEdges: Boolean,
        val interiorBusy: Float,
        val rejectedBy: String?
    ) {
        fun line(name: String): String = "%-18s spread=%6.1f blob=%.2f area=%.3f convex=%s angles=%s edge=%6.1f cov=%.2f corners=%s busy=%.2f -> %s"
            .format(name, spread, blobFraction, area, convex, anglesSane, edgeMean, coverage,
                cornersOnEdges, interiorBusy, rejectedBy ?: "ACCEPTED")
    }

    fun detect(argb: IntArray, width: Int, height: Int, targetAspect: Float = 0f): FloatArray? =
        analyse(argb, width, height, targetAspect).quad

    /** [targetAspect] is width/height the tool expects; pass 0 for "any sane shape". */
    fun analyse(argb: IntArray, width: Int, height: Int, targetAspect: Float = 0f): Analysis {
        fun refuse(why: String, spread: Float = 0f, blobFraction: Float = 0f, area: Float = 0f,
                   convex: Boolean = false, angles: Boolean = false, edgeMean: Float = 0f,
                   coverage: Float = 0f, corners: Boolean = false, busy: Float = 0f) =
            Analysis(null, spread, blobFraction, area, convex, angles, edgeMean, coverage, corners, busy, why)

        if (width < 48 || height < 48 || argb.size < width * height) return refuse("too-small")

        val step = max(1, max(width, height) / MAX_SIDE)
        val w = width / step
        val h = height / step
        if (w < 48 || h < 48) return refuse("too-small-after-step")

        val luma = IntArray(w * h)
        for (y in 0 until h) {
            val srcRow = y * step * width
            val dstRow = y * w
            for (x in 0 until w) {
                val p = argb[srcRow + x * step]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                luma[dstRow + x] = (r * 299 + g * 587 + b * 114) / 1000
            }
        }

        val blurred = boxBlur(luma, w, h)
        val spread = spread(blurred)
        if (spread < MIN_CONTRAST) return refuse("uniform-frame", spread = spread)

        val threshold = otsu(blurred)
        val mask = BooleanArray(w * h) { blurred[it] > threshold }
        val blob = largestBlob(mask, w, h) ?: return refuse("no-blob", spread = spread)
        val blobFraction = blob.count.toFloat() / (w * h)
        if (blob.count < (w * h * MIN_AREA_FRACTION).toInt()) {
            return refuse("blob-too-small", spread, blobFraction)
        }

        val quad = cornersOf(blob, w, h)
            ?: return refuse("no-corners", spread, blobFraction)
        val area = polygonArea(quad)
        val convex = isConvex(quad)
        val angles = anglesSane(quad)
        val (edgeMean, coverage) = boundaryProfile(blurred, w, h, quad)
        val cornersOk = cornersOnEdges(blurred, w, h, quad)
        val busy = interiorBusy(blurred, w, h, quad)

        fun report(why: String?) = Analysis(
            if (why == null) quad else null, spread, blobFraction, area, convex, angles,
            edgeMean, coverage, cornersOk, busy, why
        )

        if (area < MIN_AREA_FRACTION || area > MAX_AREA_FRACTION) return report("area")
        if (!convex) return report("not-convex")
        if (!angles) return report("angles")
        if (targetAspect > 0f && !aspectMatches(quad, w, h, targetAspect)) return report("aspect")
        if (edgeMean < MIN_EDGE_STRENGTH) return report("edge-mean")
        if (coverage < MIN_SIDE_COVERAGE) return report("edge-coverage")
        if (!cornersOk) return report("corners")
        if (busy > MAX_INTERIOR_BUSY) return report("interior-busy")
        return report(null)
    }

    private class Blob(val count: Int, val pixels: IntArray)

    private fun largestBlob(mask: BooleanArray, w: Int, h: Int): Blob? {
        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var best: Blob? = null
        for (start in 0 until w * h) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            val members = ArrayList<Int>()
            while (head < tail) {
                val i = queue[head++]
                members.add(i)
                val x = i % w
                val y = i / w
                if (x > 0 && mask[i - 1] && !seen[i - 1]) { seen[i - 1] = true; queue[tail++] = i - 1 }
                if (x < w - 1 && mask[i + 1] && !seen[i + 1]) { seen[i + 1] = true; queue[tail++] = i + 1 }
                if (y > 0 && mask[i - w] && !seen[i - w]) { seen[i - w] = true; queue[tail++] = i - w }
                if (y < h - 1 && mask[i + w] && !seen[i + w]) { seen[i + w] = true; queue[tail++] = i + w }
            }
            if (best == null || members.size > best.count) {
                best = Blob(members.size, members.toIntArray())
            }
        }
        return best
    }

    /** The four extreme points of the blob: the outer boundary of the sheet. */
    private fun cornersOf(blob: Blob, w: Int, h: Int): FloatArray? {
        if (blob.count < 4) return null
        var tl = -1
        var tr = -1
        var br = -1
        var bl = -1
        var sumMin = Int.MAX_VALUE
        var sumMax = Int.MIN_VALUE
        var diffMin = Int.MAX_VALUE
        var diffMax = Int.MIN_VALUE
        for (index in blob.pixels) {
            val x = index % w
            val y = index / w
            val sum = x + y
            val diff = x - y
            if (sum < sumMin) { sumMin = sum; tl = index }
            if (sum > sumMax) { sumMax = sum; br = index }
            if (diff > diffMax) { diffMax = diff; tr = index }
            if (diff < diffMin) { diffMin = diff; bl = index }
        }
        if (tl < 0 || tr < 0 || br < 0 || bl < 0) return null
        val corners = intArrayOf(tl, tr, br, bl)
        val quad = FloatArray(8)
        var cx = 0f
        var cy = 0f
        for (c in corners) {
            cx += (c % w) / 4f
            cy += (c / w) / 4f
        }
        for (k in 0 until 4) {
            val x = (corners[k] % w).toFloat()
            val y = (corners[k] / w).toFloat()
            // a hair outward, so the paper edge sits just inside the frame
            quad[k * 2] = ((x + (x - cx) * 0.02f) / w).coerceIn(0f, 1f)
            quad[k * 2 + 1] = ((y + (y - cy) * 0.02f) / h).coerceIn(0f, 1f)
        }
        return quad
    }

    fun polygonArea(quad: FloatArray): Float {
        var sum = 0f
        for (i in 0 until 4) {
            val x1 = quad[i * 2]
            val y1 = quad[i * 2 + 1]
            val x2 = quad[((i + 1) % 4) * 2]
            val y2 = quad[((i + 1) % 4) * 2 + 1]
            sum += x1 * y2 - x2 * y1
        }
        return abs(sum) / 2f
    }

    fun isConvex(quad: FloatArray): Boolean {
        var sign = 0
        for (i in 0 until 4) {
            val ax = quad[i * 2]
            val ay = quad[i * 2 + 1]
            val bx = quad[((i + 1) % 4) * 2]
            val by = quad[((i + 1) % 4) * 2 + 1]
            val cx = quad[((i + 2) % 4) * 2]
            val cy = quad[((i + 2) % 4) * 2 + 1]
            val cross = (bx - ax) * (cy - by) - (by - ay) * (cx - bx)
            val s = if (cross > 0f) 1 else if (cross < 0f) -1 else 0
            if (s == 0) return false
            if (sign == 0) sign = s else if (s != sign) return false
        }
        return true
    }

    fun anglesSane(quad: FloatArray): Boolean {
        for (i in 0 until 4) {
            val prev = (i + 3) % 4
            val next = (i + 1) % 4
            val v1x = quad[prev * 2] - quad[i * 2]
            val v1y = quad[prev * 2 + 1] - quad[i * 2 + 1]
            val v2x = quad[next * 2] - quad[i * 2]
            val v2y = quad[next * 2 + 1] - quad[i * 2 + 1]
            val angle = Math.toDegrees(atan2((v1x * v2y - v1y * v2x).toDouble(), (v1x * v2x + v1y * v2y).toDouble()))
            val a = abs(angle).toFloat()
            if (a < MIN_ANGLE || a > MAX_ANGLE) return false
        }
        return true
    }

    /** The quad's long side over its short side, compared with what the tool expects. */
    fun aspectOf(quad: FloatArray, width: Int, height: Int): Float {
        fun side(a: Int, b: Int): Float {
            val dx = (quad[a * 2] - quad[b * 2]) * width
            val dy = (quad[a * 2 + 1] - quad[b * 2 + 1]) * height
            return sqrt(dx * dx + dy * dy)
        }
        val top = side(0, 1)
        val bottom = side(3, 2)
        val left = side(0, 3)
        val right = side(1, 2)
        val horizontal = (top + bottom) / 2f
        val vertical = (left + right) / 2f
        if (horizontal <= 0f || vertical <= 0f) return 0f
        return max(horizontal, vertical) / min(horizontal, vertical)
    }

    /**
     * How far the quad's shape is from [targetAspect], in log space, accepting either way up.
     * Log space keeps a card at 30 degrees as close to a card as a card lying flat.
     */
    fun aspectDistance(quad: FloatArray, width: Int, height: Int, targetAspect: Float): Float {
        val aspect = aspectOf(quad, width, height)
        if (aspect <= 0f || targetAspect <= 0f) return Float.MAX_VALUE
        val direct = abs(kotlin.math.ln(aspect / targetAspect))
        val flipped = abs(kotlin.math.ln(aspect * targetAspect))
        return min(direct, flipped)
    }

    fun aspectMatches(quad: FloatArray, width: Int, height: Int, targetAspect: Float): Boolean =
        aspectDistance(quad, width, height, targetAspect) <= ASPECT_LOG_TOLERANCE

    /** Which of the two shapes the quad is closer to; a rule that survives perspective. */
    fun closerTo(
        quad: FloatArray,
        width: Int,
        height: Int,
        firstAspect: Float,
        secondAspect: Float
    ): Boolean = aspectDistance(quad, width, height, firstAspect) <
        aspectDistance(quad, width, height, secondAspect)

    /** How spread out the brightness is; a blank wall sits near zero. */
    private fun spread(luma: IntArray): Float {
        if (luma.isEmpty()) return 0f
        var sum = 0.0
        for (v in luma) sum += v
        val mean = sum / luma.size
        var variance = 0.0
        for (v in luma) {
            val d = v - mean
            variance += d * d
        }
        return kotlin.math.sqrt(variance / luma.size).toFloat()
    }

    /**
     * How strong the brightness step is along the quad's sides: the mean over all samples, and
     * the share of samples that clear a minimum. A real paper edge is strong along its whole
     * length; a book cover's printed border is strong in places and flat in others.
     */
    private fun boundaryProfile(luma: IntArray, w: Int, h: Int, quad: FloatArray): Pair<Float, Float> {
        fun at(x: Float, y: Float): Int {
            val xi = x.toInt().coerceIn(0, w - 1)
            val yi = y.toInt().coerceIn(0, h - 1)
            return luma[yi * w + xi]
        }
        var total = 0f
        var strong = 0
        var count = 0
        val step = 3f
        for (side in 0 until 4) {
            val ax = quad[side * 2] * w
            val ay = quad[side * 2 + 1] * h
            val bx = quad[((side + 1) % 4) * 2] * w
            val by = quad[((side + 1) % 4) * 2 + 1] * h
            val dx = bx - ax
            val dy = by - ay
            val length = kotlin.math.sqrt(dx * dx + dy * dy)
            if (length < 1f) continue
            val nx = -dy / length
            val ny = dx / length
            for (t in 0..20) {
                val f = t / 20f
                val px = ax + dx * f
                val py = ay + dy * f
                val inside = at(px - nx * step, py - ny * step)
                val outside = at(px + nx * step, py + ny * step)
                val diff = abs(inside - outside).toFloat()
                total += diff
                if (diff >= MIN_SAMPLE_STRENGTH) strong++
                count++
            }
        }
        if (count == 0) return 0f to 0f
        return (total / count) to (strong.toFloat() / count)
    }

    /** Each corner has to sit on a real luminance change, not in the middle of a flat cover. */
    private fun cornersOnEdges(luma: IntArray, w: Int, h: Int, quad: FloatArray): Boolean {
        fun at(x: Float, y: Float): Int {
            val xi = x.toInt().coerceIn(0, w - 1)
            val yi = y.toInt().coerceIn(0, h - 1)
            return luma[yi * w + xi]
        }
        var cx = 0f
        var cy = 0f
        for (i in 0 until 4) {
            cx += quad[i * 2] / 4f
            cy += quad[i * 2 + 1] / 4f
        }
        val step = 4f
        for (i in 0 until 4) {
            val px = quad[i * 2] * w
            val py = quad[i * 2 + 1] * h
            var dx = cx * w - px
            var dy = cy * h - py
            val length = kotlin.math.sqrt(dx * dx + dy * dy)
            if (length < 1f) return false
            dx /= length
            dy /= length
            val inward = at(px + dx * step, py + dy * step)
            val outward = at(px - dx * step, py - dy * step)
            if (abs(inward - outward) < MIN_CORNER_STRENGTH) return false
        }
        return true
    }

    /**
     * The share of a 12x12 grid inside the quad whose cell holds a strong local gradient.
     * Empty paper reads low, a printed cover or a photo reads high.
     */
    private fun interiorBusy(luma: IntArray, w: Int, h: Int, quad: FloatArray): Float {
        val grid = 12
        val patch = 2
        var cells = 0
        var strong = 0
        for (gy in 0 until grid) {
            for (gx in 0 until grid) {
                val u = (gx + 0.5f) / grid
                val v = (gy + 0.5f) / grid
                val px = ((1 - u) * (1 - v) * quad[0] + u * (1 - v) * quad[2] +
                    u * v * quad[4] + (1 - u) * v * quad[6]) * w
                val py = ((1 - u) * (1 - v) * quad[1] + u * (1 - v) * quad[3] +
                    u * v * quad[5] + (1 - u) * v * quad[7]) * h
                val xi = px.toInt().coerceIn(0, w - 1)
                val yi = py.toInt().coerceIn(0, h - 1)
                val x0 = (xi - patch).coerceAtLeast(0)
                val x1 = (xi + patch + 1).coerceAtMost(w)
                val y0 = (yi - patch).coerceAtLeast(0)
                val y1 = (yi + patch + 1).coerceAtMost(h)
                if (x1 - x0 < 2 || y1 - y0 < 2) continue
                var horizontal = 0f
                var horizontalCount = 0
                for (y in y0 until y1) {
                    for (x in x0 until x1 - 1) {
                        horizontal += abs(luma[y * w + x + 1] - luma[y * w + x])
                        horizontalCount++
                    }
                }
                var vertical = 0f
                var verticalCount = 0
                for (y in y0 until y1 - 1) {
                    for (x in x0 until x1) {
                        vertical += abs(luma[(y + 1) * w + x] - luma[y * w + x])
                        verticalCount++
                    }
                }
                if (horizontalCount == 0 || verticalCount == 0) continue
                // mean horizontal step plus mean vertical step, the same measure the
                // calibration port used, so the two tables can be compared line by line
                val grad = horizontal / horizontalCount + vertical / verticalCount
                cells++
                if (grad > 18f) strong++
            }
        }
        return if (cells == 0) 1f else strong.toFloat() / cells
    }

    private fun boxBlur(src: IntArray, w: Int, h: Int): IntArray {
        val out = IntArray(src.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0
                var n = 0
                for (dy in -1..1) {
                    val yy = y + dy
                    if (yy < 0 || yy >= h) continue
                    for (dx in -1..1) {
                        val xx = x + dx
                        if (xx < 0 || xx >= w) continue
                        sum += src[yy * w + xx]
                        n++
                    }
                }
                out[y * w + x] = sum / n
            }
        }
        return out
    }

    private fun otsu(luma: IntArray): Int {
        val hist = IntArray(256)
        for (v in luma) hist[v.coerceIn(0, 255)]++
        val total = luma.size
        var sum = 0.0
        for (i in 0 until 256) sum += i.toDouble() * hist[i]
        var sumB = 0.0
        var wB = 0
        var best = 0.0
        var threshold = 128
        for (i in 0 until 256) {
            wB += hist[i]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += i.toDouble() * hist[i]
            val mB = sumB / wB
            val mF = (sum - sumB) / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) {
                best = between
                threshold = i
            }
        }
        return threshold
    }
}
