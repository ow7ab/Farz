package com.farz.smartorganizer.engine

import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Multi-selection controller supporting individual, filtered, date-range, incoming, and outgoing bulk selections.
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

    fun selectAll(ids: Collection<String>) {
        _selectedIds.value = ids.toSet()
    }

    fun selectByDirection(rows: Collection<ReceiptArchiveRow>, direction: TransactionDirection) {
        _selectedIds.value = rows.filter { it.direction == direction }.map { it.transactionId }.toSet()
    }

    fun selectByDateRange(rows: Collection<ReceiptArchiveRow>, startDate: String, endDate: String) {
        _selectedIds.value = rows
            .filter { row ->
                val d = row.transactionDate ?: return@filter false
                d >= startDate && d <= endDate
            }
            .map { it.transactionId }
            .toSet()
    }

    fun clear() {
        _selectedIds.value = emptySet()
    }
}
