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

    static Object forId(final UUID id) {
        if (id == null) {
            return LOCKS[0]; // simplified from below for UUID(0, 0)
        }
        return LOCKS[Math.floorMod(id.hashCode(), LOCKS.length)];
    }

    private static long order(final UUID id) {
        if (id == null) {
            return Long.MIN_VALUE;
        }
        return id.getMostSignificantBits() ^ id.getLeastSignificantBits();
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
        if (first == null || second == null || first.equals(second)) {
            return withLock(first != null ? first : second, action);
        }

        UUID a = first;
        UUID b = second;
        final long oa = order(a);
        final long ob = order(b);
        if (oa > ob) {
            a = second;
            b = first;
        } else if (oa == ob) {
            if (a.compareTo(b) > 0) {
                a = second;
                b = first;
            }
        }

        final Object lockA = forId(a);
        final Object lockB = forId(b);
        if (lockA == lockB) {
            // Same stripe: one monitor is enough.
            synchronized (lockA) {
                return action.get();
            }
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
