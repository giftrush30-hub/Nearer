package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioTimelineUndoHistoryTest {
    @Test fun undoAndRedoRestoreSnapshotsInReverseOrder() {
        val history = StudioTimelineUndoHistory<String>()
        history.record("first", "second")
        history.record("second", "third")

        assertEquals("second", history.undo("third"))
        assertEquals("third", history.redo("second"))
        assertEquals(2, history.undoCount)
        assertEquals(0, history.redoCount)
    }

    @Test fun newEditAfterUndoClearsRedoBranch() {
        val history = StudioTimelineUndoHistory<String>()
        history.record("a", "b")
        assertEquals("a", history.undo("b"))
        history.record("a", "c")

        assertFalse(history.canRedo)
        assertEquals("a", history.undo("c"))
    }

    @Test fun duplicateSnapshotsDoNotCreateHistoryEntries() {
        val history = StudioTimelineUndoHistory<String>()
        history.record("same", "same")
        assertFalse(history.canUndo)
        assertNull(history.undo("same"))
    }

    @Test fun historyRetainsOnlyTheNewestBoundedEntries() {
        val history = StudioTimelineUndoHistory<Int>(maxEntries = 2)
        history.record(0, 1)
        history.record(1, 2)
        history.record(2, 3)

        assertEquals(2, history.undoCount)
        assertEquals(2, history.undo(3))
        assertEquals(1, history.undo(2))
        assertNull(history.undo(1))
    }

    @Test fun clearRemovesBothUndoAndRedoEntries() {
        val history = StudioTimelineUndoHistory<String>()
        history.record("a", "b")
        history.undo("b")
        history.clear()

        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
    }
}
