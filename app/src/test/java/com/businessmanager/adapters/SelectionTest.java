package com.businessmanager.adapters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class SelectionTest {

    @Test
    public void longPressStartsTapToggles() {
        Selection s = new Selection();
        int[] changes = {0};
        s.setListener(x -> changes[0]++);
        assertFalse(s.isActive());
        s.start(5);
        assertTrue(s.isActive());
        s.toggle(7);
        assertEquals(Arrays.asList(5L, 7L), s.ids());
        s.toggle(5);
        s.toggle(7); // last one unselected -> leaves selection mode
        assertFalse(s.isActive());
        assertEquals(4, changes[0]);
    }

    @Test
    public void selectAllTogglesAndRetainDropsMissing() {
        Selection s = new Selection();
        s.start(1);
        s.toggleAll(Arrays.asList(1L, 2L, 3L));
        assertEquals(3, s.size());
        s.retain(Arrays.asList(2L, 3L)); // row 1 was deleted / filtered out
        assertEquals(Arrays.asList(2L, 3L), s.ids());
        s.toggleAll(Arrays.asList(2L, 3L)); // all selected -> clears
        assertEquals(0, s.size());
        s.clear();
        assertFalse(s.isActive());
    }
}
