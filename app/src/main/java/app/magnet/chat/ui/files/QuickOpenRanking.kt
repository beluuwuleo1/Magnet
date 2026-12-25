package app.magnet.chat.ui.files

/** Keeps only the best 80 paths, rather than sorting and retaining all matches. */
internal fun rankQuickOpen(paths: List<String>, query: String): List<String> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return paths.take(80)
    fun score(path: String): Int? {
        val lower = path.lowercase()
        val name = lower.substringAfterLast('/')
        if (name == needle) return 0
        if (name.startsWith(needle)) return 10 + name.length
        if (name.contains(needle)) return 100 + name.indexOf(needle)
        if (lower.contains(needle)) return 200 + lower.indexOf(needle)
        var from = 0
        var distance = 0
        for (c in needle) {
            val at = lower.indexOf(c, from)
            if (at < 0) return null
            distance += at - from
            from = at + 1
        }
        return 400 + distance + lower.length
    }
    val order = compareBy<Pair<Int, String>> { it.first }.thenBy { it.second.length }.thenBy { it.second }
    val best = java.util.PriorityQueue(80, order.reversed())
    for (path in paths) {
        val rank = score(path) ?: continue
        val candidate = rank to path
        if (best.size < 80) best.add(candidate)
        else if (order.compare(candidate, best.peek()) < 0) {
            best.poll()
            best.add(candidate)
        }
    }
    return best.sortedWith(order).map { it.second }
}
