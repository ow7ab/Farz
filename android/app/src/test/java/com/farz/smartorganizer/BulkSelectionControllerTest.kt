package com.farz.smartorganizer

import com.farz.smartorganizer.engine.BulkSelectionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkSelectionControllerTest {

    @Test
    fun supportsToggleSelectAllInvertAndClear() {
        val controller = BulkSelectionController()
        val items = listOf("a", "b", "c", "d")

        controller.toggle("a")
        controller.toggle("c")
        assertEquals(setOf("a", "c"), controller.selectedIds.value)

        controller.invert(items)
        assertEquals(setOf("b", "d"), controller.selectedIds.value)

        controller.selectAll(items)
        assertEquals(4, controller.count)

        controller.clear()
        assertTrue(controller.selectedIds.value.isEmpty())
    }
}
