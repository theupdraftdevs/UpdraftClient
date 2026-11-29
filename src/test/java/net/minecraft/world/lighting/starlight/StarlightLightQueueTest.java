package net.minecraft.world.lighting.starlight;

import java.util.ArrayDeque;
import java.util.Random;
import java.util.NoSuchElementException;

/**
 * Dependency-free regression tests for the primitive light work queue.
 * Run through the testStarlightLightQueue Gradle task.
 */
public final class StarlightLightQueueTest {
    private StarlightLightQueueTest() {
    }

    public static void main(String[] args) {
        testPriorityAndFifo();
        testGrowthAndDuplicates();
        testWrappedGrowthWithSmallCapacity();
        testSmallCapacityStress();
        testInitialCapacityValidation();
        testClearAndReuse();
        testInvalidLevels();
        testEmptyPollAndClearState();
        testAgainstReferenceQueue();
        testInterleavedOperations();
        System.out.println("StarlightLightQueue: all tests passed");
    }

    private static void testPriorityAndFifo() {
        StarlightLightQueue queue = new StarlightLightQueue();
        queue.enqueue(9, 90L);
        queue.enqueue(2, 20L);
        queue.enqueue(2, 21L);
        queue.enqueue(15, 150L);

        assertEntry(queue, 20L, 2);
        assertEntry(queue, 21L, 2);
        assertEntry(queue, 90L, 9);
        assertEntry(queue, 150L, 15);
        assertTrue(queue.isEmpty(), "queue should be empty");
    }

    private static void testGrowthAndDuplicates() {
        StarlightLightQueue queue = new StarlightLightQueue();
        for (int i = 0; i < 4096; ++i) {
            queue.enqueue(7, i);
        }
        for (int i = 0; i < 4096; ++i) {
            assertEntry(queue, i, 7);
        }
        assertTrue(queue.isEmpty(), "grown queue should be empty");
    }


    private static void testWrappedGrowthWithSmallCapacity() {
        StarlightLightQueue queue = new StarlightLightQueue(2);
        queue.enqueue(6, 10L);
        queue.enqueue(6, 11L);
        assertEntry(queue, 10L, 6);
        queue.enqueue(6, 12L);
        queue.enqueue(6, 13L); // Forces growth while the ring is wrapped.

        assertEntry(queue, 11L, 6);
        assertEntry(queue, 12L, 6);
        assertEntry(queue, 13L, 6);
        assertTrue(queue.isEmpty(), "wrapped growth should preserve FIFO order");
    }


    private static void testSmallCapacityStress() {
        StarlightLightQueue queue = new StarlightLightQueue(3);
        @SuppressWarnings("unchecked")
        ArrayDeque<Long>[] reference = new ArrayDeque[StarlightLightQueue.LEVEL_COUNT];
        for (int i = 0; i < reference.length; ++i) {
            reference[i] = new ArrayDeque<Long>();
        }

        Random random = new Random(0x57A2L);
        for (int i = 0; i < 50000; ++i) {
            boolean shouldPoll = random.nextInt(2) == 0;
            if (shouldPoll && hasEntries(reference)) {
                int expectedLevel = firstNonEmptyLevel(reference);
                long expectedPosition = reference[expectedLevel].removeFirst();
                assertEntry(queue, expectedPosition, expectedLevel);
            } else {
                int level = random.nextInt(StarlightLightQueue.LEVEL_COUNT);
                long position = random.nextLong();
                queue.enqueue(level, position);
                reference[level].addLast(position);
            }

            int expectedSize = 0;
            for (ArrayDeque<Long> bucket : reference) {
                expectedSize += bucket.size();
            }
            if (queue.size() != expectedSize) {
                throw new AssertionError("queue size mismatch: expected " + expectedSize
                        + " but got " + queue.size());
            }
        }

        for (int level = 0; level < reference.length; ++level) {
            while (!reference[level].isEmpty()) {
                assertEntry(queue, reference[level].removeFirst(), level);
            }
        }
        assertTrue(queue.isEmpty(), "small-capacity stress should drain queue");
        assertTrue(queue.size() == 0, "drained queue size should be zero");
    }

    private static void testInitialCapacityValidation() {
        assertThrows(new Runnable() {
            public void run() {
                new StarlightLightQueue(0);
            }
        }, "zero initial capacity should be rejected");
        assertThrows(new Runnable() {
            public void run() {
                new StarlightLightQueue(-1);
            }
        }, "negative initial capacity should be rejected");
    }

    private static void testClearAndReuse() {
        StarlightLightQueue queue = new StarlightLightQueue();
        queue.enqueue(0, 1L);
        queue.enqueue(4, 2L);
        queue.clear();
        assertTrue(queue.isEmpty(), "clear should empty queue");
        queue.enqueue(3, 99L);
        assertEntry(queue, 99L, 3);
        assertTrue(queue.isEmpty(), "reused queue should be empty");
    }

    private static void testInvalidLevels() {
        StarlightLightQueue queue = new StarlightLightQueue();
        assertThrows(new Runnable() {
            public void run() {
                queue.enqueue(-1, 1L);
            }
        }, "negative level should be rejected");
        assertThrows(new Runnable() {
            public void run() {
                queue.enqueue(16, 1L);
            }
        }, "level above 15 should be rejected");
        assertTrue(queue.isEmpty(), "invalid enqueues must not change the queue");
    }

    private static void testInterleavedOperations() {
        StarlightLightQueue queue = new StarlightLightQueue();
        @SuppressWarnings("unchecked")
        ArrayDeque<Long>[] reference = new ArrayDeque[StarlightLightQueue.LEVEL_COUNT];
        for (int i = 0; i < reference.length; ++i) {
            reference[i] = new ArrayDeque<Long>();
        }

        Random random = new Random(0xC1AC1E);
        for (int i = 0; i < 30000; ++i) {
            boolean shouldPoll = random.nextInt(3) == 0;
            if (shouldPoll && hasEntries(reference)) {
                int expectedLevel = firstNonEmptyLevel(reference);
                long expectedPosition = reference[expectedLevel].removeFirst();
                assertEntry(queue, expectedPosition, expectedLevel);
            } else {
                int level = random.nextInt(StarlightLightQueue.LEVEL_COUNT);
                long position = random.nextLong();
                queue.enqueue(level, position);
                reference[level].addLast(position);
            }
        }

        for (int expectedLevel = 0; expectedLevel < reference.length; ++expectedLevel) {
            while (!reference[expectedLevel].isEmpty()) {
                assertEntry(queue, reference[expectedLevel].removeFirst(), expectedLevel);
            }
        }
        assertTrue(queue.isEmpty(), "interleaved comparison should drain queue");
    }

    private static boolean hasEntries(ArrayDeque<Long>[] reference) {
        for (ArrayDeque<Long> bucket : reference) {
            if (!bucket.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static int firstNonEmptyLevel(ArrayDeque<Long>[] reference) {
        for (int i = 0; i < reference.length; ++i) {
            if (!reference[i].isEmpty()) {
                return i;
            }
        }
        throw new AssertionError("reference queue is empty");
    }

    private static void assertNoSuchElement(Runnable action, String message) {
        try {
            action.run();
        } catch (NoSuchElementException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    private static void assertThrows(Runnable action, String message) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    private static void testEmptyPollAndClearState() {
        final StarlightLightQueue queue = new StarlightLightQueue();
        assertNoSuchElement(new Runnable() {
            public void run() {
                queue.poll();
            }
        }, "polling an empty queue should fail");

        queue.enqueue(5, 123L);
        assertEntry(queue, 123L, 5);
        queue.clear();
        if (queue.getLastPolledLevel() != -1) {
            throw new AssertionError("clear should reset the last polled level");
        }
        assertNoSuchElement(new Runnable() {
            public void run() {
                queue.poll();
            }
        }, "polling after clear should fail");
    }

    private static void testAgainstReferenceQueue() {
        StarlightLightQueue queue = new StarlightLightQueue();
        @SuppressWarnings("unchecked")
        ArrayDeque<Long>[] reference = new ArrayDeque[StarlightLightQueue.LEVEL_COUNT];
        for (int i = 0; i < reference.length; ++i) {
            reference[i] = new ArrayDeque<Long>();
        }

        Random random = new Random(0x51A71L);
        for (int i = 0; i < 12000; ++i) {
            int level = random.nextInt(StarlightLightQueue.LEVEL_COUNT);
            long position = random.nextLong();
            queue.enqueue(level, position);
            reference[level].addLast(position);
        }

        for (int expectedLevel = 0; expectedLevel < reference.length; ++expectedLevel) {
            while (!reference[expectedLevel].isEmpty()) {
                long expectedPosition = reference[expectedLevel].removeFirst();
                assertEntry(queue, expectedPosition, expectedLevel);
            }
        }
        assertTrue(queue.isEmpty(), "reference comparison should drain queue");
    }

    private static void assertEntry(StarlightLightQueue queue, long position, int level) {
        long actual = queue.poll();
        if (actual != position || queue.getLastPolledLevel() != level) {
            throw new AssertionError("Expected (" + level + ", " + position + ") but got ("
                    + queue.getLastPolledLevel() + ", " + actual + ")");
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
