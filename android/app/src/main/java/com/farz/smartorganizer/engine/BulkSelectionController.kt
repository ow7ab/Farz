package com.farz.smartorganizer.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Reusable bulk multi-selection engine used independently in Image Library and Banking Library.
 */
class BulkSelectionController {
    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    val count: Int get() = _selectedIds.value.size

    fun toggle(id: String) {
        _selectedIds.update { current ->
            if (current.contains(id)) current - id else current + id
        }
    }

    fun selectAll(visibleIds: Collection<String>) {
        _selectedIds.value = visibleIds.toSet()
    }

    fun selectFiltered(filteredIds: Collection<String>) {
        _selectedIds.update { it + filteredIds }
    }

    fun invert(visibleIds: Collection<String>) {
        _selectedIds.update { current ->
            visibleIds.filterNot { current.contains(it) }.toSet()
        }
    }

    fun clear() {
        _selectedIds.value = emptySet()
    }
}
