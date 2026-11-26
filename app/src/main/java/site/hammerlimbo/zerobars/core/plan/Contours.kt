package site.hammerlimbo.zerobars.core.plan

/** Contour lines from an elevation grid (marching squares), joined into polylines and smoothed. Pure code. */
object Contours {
    /** [e] is rows over latitude (south to north) by columns over longitude. Returns (level, polyline of (i, j)). */
    fun lines(e: Array<DoubleArray>, interval: Int): List<Pair<Int, List<Pair<Double, Double>>>> {
        val n = e.size; val m = e[0].size
        var lo = Double.MAX_VALUE; var hi = -Double.MAX_VALUE
        e.forEach { r -> r.forEach { lo = minOf(lo, it); hi = maxOf(hi, it) } }
        val out = mutableListOf<Pair<Int, List<Pair<Double, Double>>>>()
        var level = ((lo / interval).toInt() + 1) * interval
        while (level <= hi) {
            join(segments(e, n, m, level.toDouble())).filter { it.size >= 4 }.forEach { out += level to chaikin(it) }
            level += interval
        }
        return out
    }

    private fun segments(e: Array<DoubleArray>, n: Int, m: Int, level: Double): List<Pair<Pair<Double, Double>, Pair<Double, Double>>> {
        val segs = mutableListOf<Pair<Pair<Double, Double>, Pair<Double, Double>>>()
        for (i in 0 until n - 1) for (j in 0 until m - 1) {
            val c = arrayOf(i to j, i to j + 1, i + 1 to j + 1, i + 1 to j)
            val v = c.map { (a, b) -> e[a][b] }
            val pts = mutableListOf<Pair<Double, Double>>()
            for (k in 0 until 4) {
                val a = k; val b = (k + 1) % 4
                if ((v[a] < level) != (v[b] < level)) {
                    val t = (level - v[a]) / (v[b] - v[a])
                    pts += (c[a].first + (c[b].first - c[a].first) * t) to (c[a].second + (c[b].second - c[a].second) * t)
                }
            }
            if (pts.size == 2) segs += pts[0] to pts[1]
            else if (pts.size == 4) { segs += pts[0] to pts[1]; segs += pts[2] to pts[3] }
        }
        return segs
    }

    private fun key(p: Pair<Double, Double>) = Math.round(p.first * 1e6) to Math.round(p.second * 1e6)

    private fun join(segs: List<Pair<Pair<Double, Double>, Pair<Double, Double>>>): List<List<Pair<Double, Double>>> {
        val ends = HashMap<Pair<Long, Long>, MutableList<Int>>()
        segs.forEachIndexed { i, s -> ends.getOrPut(key(s.first)) { mutableListOf() } += i; ends.getOrPut(key(s.second)) { mutableListOf() } += i }
        val used = BooleanArray(segs.size)
        val lines = mutableListOf<List<Pair<Double, Double>>>()
        for (i in segs.indices) {
            if (used[i]) continue
            used[i] = true
            val line = ArrayDeque(listOf(segs[i].first, segs[i].second))
            for (forward in listOf(true, false)) {
                while (true) {
                    val tip = if (forward) line.last() else line.first()
                    val next = ends[key(tip)]?.firstOrNull { !used[it] } ?: break
                    used[next] = true
                    val s = segs[next]
                    val other = if (key(s.first) == key(tip)) s.second else s.first
                    if (forward) line.addLast(other) else line.addFirst(other)
                }
            }
            lines += line.toList()
        }
        return lines
    }

    private fun chaikin(line: List<Pair<Double, Double>>, rounds: Int = 2): List<Pair<Double, Double>> {
        var l = line
        repeat(rounds) {
            if (l.size < 3) return l
            val o = mutableListOf(l.first())
            for ((a, b) in l.zipWithNext()) {
                o += (0.75 * a.first + 0.25 * b.first) to (0.75 * a.second + 0.25 * b.second)
                o += (0.25 * a.first + 0.75 * b.first) to (0.25 * a.second + 0.75 * b.second)
            }
            o += l.last(); l = o
        }
        return l
    }
}
