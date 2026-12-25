package io.seatlayer.android.compose

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties

/* What a screen reader would find out about one node of the rendered picker. */

/** Whether this subtree has a NAME — a role alone is not one. */
internal fun named(node: SemanticsNode): Boolean {
    val config = node.config
    val own = config.contains(SemanticsProperties.ContentDescription) ||
        config.contains(SemanticsProperties.Text)
    return own || node.children.any(::named)
}

/** Whether [node] or anything above it holds focus. */
internal fun isFocused(node: SemanticsNode): Boolean {
    var walk: SemanticsNode? = node
    while (walk != null) {
        if (walk.config.getOrElseNullable(SemanticsProperties.Focused) { null } == true) {
            return true
        }
        walk = walk.parent
    }
    return false
}

/** Whether [node] or anything above it has been marked inert. */
internal fun hiddenFromAccessibility(node: SemanticsNode): Boolean {
    var walk: SemanticsNode? = node
    while (walk != null) {
        if (walk.config.contains(SemanticsProperties.HideFromAccessibility)) return true
        walk = walk.parent
    }
    return false
}

/** Everything written inside [node], in tree order. */
internal fun spokenText(node: SemanticsNode): String {
    val parts = mutableListOf<String>()
    fun walk(current: SemanticsNode) {
        current.config.getOrElseNullable(SemanticsProperties.Text) { null }
            ?.forEach { parts += it.text }
        current.children.forEach(::walk)
    }
    walk(node)
    return parts.joinToString(" ")
}

/** Every traversal index between [node] and the root, nearest first. */
internal fun orderPath(node: SemanticsNode): List<Float> {
    val path = mutableListOf<Float>()
    var walk: SemanticsNode? = node
    while (walk != null) {
        walk.config.getOrElseNullable(SemanticsProperties.TraversalIndex) { null }
            ?.let(path::add)
        walk = walk.parent
    }
    return path
}
