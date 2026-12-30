package com.vse.files.domain

data class OutlineNodeSpec(
    val title: String,
    val pageIndex: Int,
    val isOpen: Boolean = true,
    val children: List<OutlineNodeSpec> = emptyList()
)

/**
 * Pure-Kotlin helper that validates and remaps PDF Table-of-Contents (outline) trees
 * when rebuilding pages (e.g. during permanent page redaction), capping depth and node count.
 */
object PdfOutlineRemapRules {

    const val DEFAULT_MAX_DEPTH = 6
    const val DEFAULT_MAX_NODES = 500

    fun sanitizeOutlineTree(
        nodes: List<OutlineNodeSpec>,
        totalPages: Int,
        maxDepth: Int = DEFAULT_MAX_DEPTH,
        maxNodes: Int = DEFAULT_MAX_NODES
    ): List<OutlineNodeSpec> {
        require(totalPages >= 0) { "Total pages cannot be negative" }
        require(maxDepth >= 1 && maxNodes >= 1) { "Bounds must be positive" }
        if (totalPages == 0 || nodes.isEmpty()) return emptyList()
        var budget = maxNodes

        fun walk(list: List<OutlineNodeSpec>, depth: Int): List<OutlineNodeSpec> {
            if (depth > maxDepth || budget <= 0) return emptyList()
            val out = ArrayList<OutlineNodeSpec>()
            for (n in list) {
                if (budget <= 0) break
                val cleanTitle = n.title.trim()
                if (cleanTitle.isEmpty() || n.pageIndex !in 0 until totalPages) continue
                budget--
                val cleanChildren = if (depth < maxDepth && n.children.isNotEmpty() && budget > 0) {
                    walk(n.children, depth + 1)
                } else {
                    emptyList()
                }
                out.add(
                    OutlineNodeSpec(
                        title = cleanTitle,
                        pageIndex = n.pageIndex,
                        isOpen = n.isOpen,
                        children = cleanChildren
                    )
                )
            }
            return out
        }

        return walk(nodes, 1)
    }

    fun countNodes(nodes: List<OutlineNodeSpec>): Int =
        nodes.sumOf { 1 + countNodes(it.children) }
}
