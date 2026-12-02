package com.yehor.finora.ui.categories

import com.yehor.finora.domain.category.Category
import com.yehor.finora.domain.model.CategoryType
import com.yehor.finora.ui.common.PickerRow
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryTreeRowsTest {
    private fun row(id: Long, parent: Long?, level: Int) = PickerRow(
        category = Category(id, "c$id", null, null, CategoryType.EXPENSE, parent, 0),
        level = level, hasChildren = false, expanded = false, selectable = true, path = "c$id",
    )

    // 1 > 2 > 3, and 4 on its own; listed parents first, as fullRows gives them.
    private val rows = listOf(row(1, null, 0), row(2, 1, 1), row(3, 2, 2), row(4, null, 0))

    @Test fun `top-level rows always show`() = assertEquals(setOf(1L, 4L), CategoryListLogic.shownIds(rows, emptySet()))
    @Test fun `an expanded parent shows its children`() = assertEquals(setOf(1L, 2L, 4L), CategoryListLogic.shownIds(rows, setOf(1L)))
    @Test fun `a grandchild needs every ancestor expanded`() =
        assertEquals(setOf(1L, 4L), CategoryListLogic.shownIds(rows, setOf(2L)))
    @Test fun `a fully expanded tree shows everything`() =
        assertEquals(setOf(1L, 2L, 3L, 4L), CategoryListLogic.shownIds(rows, setOf(1L, 2L)))
}
