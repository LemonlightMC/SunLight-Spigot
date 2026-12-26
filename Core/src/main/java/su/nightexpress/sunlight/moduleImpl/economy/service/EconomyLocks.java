package su.nightexpress.sunlight.moduleImpl.economy.service;

import java.util.UUID;
import java.util.function.Supplier;

final class EconomyLocks {

    private static final int STRIPES = 128;
    private static final Object[] LOCKS = createLocks(STRIPES);

    private EconomyLocks() {
    }

    private static Object[] createLocks(final int size) {
        final Object[] locks = new Object[size];
        for (int i = 0; i < size; i++) {
            locks[i] = new Object();
        }
        return locks;
    }

    private static int index(final UUID id) {
        if (id == null) {
            return 0;
        }
        return Math.floorMod(id.hashCode(), LOCKS.length);
    }

    static Object forId(final UUID id) {
        if (id == null) {
            return LOCKS[0];
        }
        return LOCKS[Math.floorMod(id.hashCode(), LOCKS.length)];
    }

    static <T> T withLock(final UUID id, final Supplier<T> action) {
        synchronized (forId(id)) {
            return action.get();
        }
    }

    static void withLock(final UUID id, final Runnable action) {
        synchronized (forId(id)) {
            action.run();
        }
    }

    static <T> T withLocks(final UUID first, final UUID second, final Supplier<T> action) {
        if (first == null && second == null) {
            return withLock(null, action);
        }
        if (first == null) {
            return withLock(second, action);
        }
        if (second == null || first.equals(second)) {
            return withLock(first, action);
        }

        final int indexA = index(first);
        final int indexB = index(second);
        if (indexA == indexB) {
            synchronized (LOCKS[indexA]) {
                return action.get();
            }
        }

        final Object lockA;
        final Object lockB;
        if (indexA < indexB) {
            lockA = LOCKS[indexA];
            lockB = LOCKS[indexB];
        } else {
            lockA = LOCKS[indexB];
            lockB = LOCKS[indexA];
        }

        synchronized (lockA) {
            synchronized (lockB) {
                return action.get();
            }
        }
    }

    static void withLocks(final UUID first, final UUID second, final Runnable action) {
        withLocks(first, second, () -> {
            action.run();
            return null;
        });
    }
}
