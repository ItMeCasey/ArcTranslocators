package com.itmecasey.arctranslocators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RatesTest {
    private static int perSecond(Kind kind, int speed, int capacity) {
        return Rates.batch(kind, speed, capacity) * 20 / Rates.interval(kind, speed);
    }

    @Test
    void itemTable() {
        int[][] expected = {{1, 4, 16, 32, 64}, {2, 8, 32, 64, 128}, {4, 16, 64, 128, 256}, {10, 40, 160, 320, 640}, {20, 80, 320, 640, 1280}};
        for (int s = 0; s < 5; s++) {
            for (int c = 0; c < 5; c++) {
                assertEquals(expected[s][c], perSecond(Kind.ITEM, s, c));
            }
        }
    }

    @Test
    void fluidTable() {
        int[][] expected = {{250, 1000, 2000, 4000, 8000}, {500, 2000, 4000, 8000, 16000}, {1000, 4000, 8000, 16000, 32000},
                {2500, 10000, 20000, 40000, 80000}, {5000, 20000, 40000, 80000, 160000}};
        for (int s = 0; s < 5; s++) {
            for (int c = 0; c < 5; c++) {
                assertEquals(expected[s][c], perSecond(Kind.FLUID, s, c));
            }
        }
    }

    @Test
    void powerTable() {
        int[] base = {250, 1000, 4000, 16000, 64000};
        for (int s = 0; s < 5; s++) {
            for (int c = 0; c < 5; c++) {
                assertEquals(base[c] * (1 << s), Rates.batch(Kind.POWER, s, c));
            }
        }
    }

    @Test
    void buffers() {
        assertEquals(64, Rates.buffer(Kind.ITEM, 4));
        assertEquals(64_000, Rates.buffer(Kind.FLUID, 4));
        assertEquals(2_560_000, Rates.buffer(Kind.POWER, 4));
    }

    @Test
    void range() {
        assertTrue(Rates.inRange(3, 0, 0, 0));
        assertFalse(Rates.inRange(3, 1, 0, 0));
        assertTrue(Rates.inRange(3, 4, 0, 1));
        assertFalse(Rates.inRange(6, 0, 0, 1));
        assertTrue(Rates.inRange(8, 0, 0, 2));
        assertFalse(Rates.inRange(8, 1, 0, 2));
        assertEquals(8, Rates.range(9));
    }
}
