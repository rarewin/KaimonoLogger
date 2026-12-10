package org.tirasweel.kaimonologger.data

import org.tirasweel.kaimonologger.data.model.ItemDto
import java.util.Locale

private val CATEGORY_SEPARATORS = charArrayOf(',', '、', '，', ' ', '　')

fun parseCategories(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    val seen = HashSet<String>()
    raw.split(*CATEGORY_SEPARATORS).forEach { token ->
        val trimmed = token.trim()
        if (trimmed.isNotEmpty()) {
            val key = trimmed.lowercase(Locale.JAPANESE)
            if (seen.add(key)) {
                result.add(trimmed)
            }
        }
    }
    return result
}

fun formatCategories(categories: List<String>): String {
    val normalized = mutableListOf<String>()
    val seen = HashSet<String>()
    categories.forEach { raw ->
        parseCategories(raw).forEach { token ->
            val key = token.lowercase(Locale.JAPANESE)
            if (seen.add(key)) {
                normalized.add(token)
            }
        }
    }
    return normalized.joinToString(", ")
}

fun addCategoryTag(selected: List<String>, rawTag: String): List<String> {
    val result = mutableListOf<String>()
    val seen = HashSet<String>()
    (selected + parseCategories(rawTag)).forEach { token ->
        val trimmed = token.trim()
        if (trimmed.isNotEmpty()) {
            val key = trimmed.lowercase(Locale.JAPANESE)
            if (seen.add(key)) {
                result.add(trimmed)
            }
        }
    }
    return result
}

fun commitPendingCategoryInput(
    selected: List<String>,
    rawInput: String,
): Pair<List<String>, String> {
    val lastSepIndex = rawInput.indexOfLast { it in CATEGORY_SEPARATORS }
    if (lastSepIndex < 0) return selected to rawInput
    val committedPart = rawInput.substring(0, lastSepIndex)
    val remainingPart = rawInput.substring(lastSepIndex + 1)
    return addCategoryTag(selected, committedPart) to remainingPart
}

fun finalizeCategories(selected: List<String>, pendingInput: String): String =
    formatCategories(addCategoryTag(selected, pendingInput))

private data class CategoryStats(
    val displayName: String,
    val count: Int,
)

fun extractAllCategories(items: List<ItemDto>): List<String> {
    val countsByKey = LinkedHashMap<String, CategoryStats>()
    items.forEach { item ->
        parseCategories(item.category).forEach { tag ->
            val key = tag.lowercase(Locale.JAPANESE)
            val existing = countsByKey[key]
            if (existing == null) {
                countsByKey[key] = CategoryStats(displayName = tag, count = 1)
            } else {
                countsByKey[key] = existing.copy(count = existing.count + 1)
            }
        }
    }
    val collator = createJaCollator()
    return countsByKey.values
        .sortedWith(
            Comparator<CategoryStats> { a, b ->
                b.count.compareTo(a.count).takeIf { it != 0 }
                    ?: compareJaText(a.displayName, b.displayName, collator)
            },
        )
        .map { it.displayName }
}

fun suggestCategories(
    allCategories: List<String>,
    selected: List<String>,
    input: String,
    limit: Int = 8,
): List<String> {
    val selectedKeys = selected.map { it.lowercase(Locale.JAPANESE) }.toHashSet()
    val candidates = allCategories.filter { it.lowercase(Locale.JAPANESE) !in selectedKeys }
    val query = input.trim()
    if (query.isEmpty()) return candidates.take(limit)

    val prefixMatches = candidates.filter { it.startsWith(query, ignoreCase = true) }
    val containsMatches = candidates.filter {
        !it.startsWith(query, ignoreCase = true) && it.contains(query, ignoreCase = true)
    }
    return (prefixMatches + containsMatches).take(limit)
}
