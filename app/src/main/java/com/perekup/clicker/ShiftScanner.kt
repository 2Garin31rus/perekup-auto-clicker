package com.perekup.clicker

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

class ShiftScanner {

    data class ShiftCandidate(
        val label: String,
        val payout: Int,
        val x: Float,
        val y: Float
    )

    fun isWorking(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val texts = collectTexts(root)
        return texts.any { text ->
            val lower = text.lowercase()
            lower.contains("вы на смене") ||
                lower.contains("на смене") ||
                (lower.contains("осталось") && lower.contains("мин"))
        }
    }

    fun findBestAvailableShiftButton(root: AccessibilityNodeInfo?): ShiftCandidate? {
        if (root == null) return null

        val candidates = mutableListOf<ShiftCandidate>()
        scanNode(root, candidates)

        return candidates
            .filter { it.payout > 0 }
            .maxByOrNull { it.payout }
    }

    private fun scanNode(node: AccessibilityNodeInfo, out: MutableList<ShiftCandidate>) {
        val rawText = node.text?.toString()?.trim().orEmpty()
        val descText = node.contentDescription?.toString()?.trim().orEmpty()
        val combined = listOf(rawText, descText).filter { it.isNotEmpty() }.joinToString(" | ")

        if (combined.isNotEmpty()) {
            val lower = combined.lowercase()
            val looksBlocked = lower.contains("занят") ||
                lower.contains("недоступ") ||
                lower.contains("кулдаун") ||
                lower.contains("перерыв")

            if (!looksBlocked && hasMoneyMarker(lower)) {
                val payout = extractMaxPayout(combined)
                val target = findClickableAncestor(node) ?: node
                val bounds = Rect()
                target.getBoundsInScreen(bounds)

                if (bounds.width() > 0 && bounds.height() > 0) {
                    out.add(
                        ShiftCandidate(
                            label = combined,
                            payout = payout,
                            x = bounds.exactCenterX(),
                            y = bounds.exactCenterY()
                        )
                    )
                }
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            scanNode(child, out)
        }
    }

    private fun collectTexts(root: AccessibilityNodeInfo): List<String> {
        val result = mutableListOf<String>()
        fun walk(node: AccessibilityNodeInfo) {
            node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add(it) }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { result.add(it) }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                walk(child)
            }
        }
        walk(root)
        return result
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun hasMoneyMarker(lower: String): Boolean {
        return lower.contains("₽") ||
            lower.contains("руб") ||
            Regex("""\b\d{2,6}\s?р\b""").containsMatchIn(lower)
    }

    private fun extractMaxPayout(text: String): Int {
        val cleaned = text.replace('\u00A0', ' ').replace(" ", "")
        val matches = Regex("""(\d{2,7})(?:₽|руб|р)?""", RegexOption.IGNORE_CASE).findAll(cleaned)
        return matches.mapNotNull { it.groupValues[1].toIntOrNull() }.maxOrNull() ?: 0
    }
}
