package su.nightexpress.sunlight.utils;

public final class Throwing {

    private Throwing() {
    }

    @FunctionalInterface
    public static interface ThrowingRunnable {
        void run() throws Exception;
    }

    @FunctionalInterface
    public static interface ThrowingSupplier<T> {
        T get() throws Exception;
    }

    @FunctionalInterface
    public static interface ThrowingConsumer<T> {
        void accept(T value) throws Exception;
    }

    @FunctionalInterface
    public static interface ThrowingBiConsumer<T, U> {
        void accept(T first, U second) throws Exception;
    }

    @FunctionalInterface
    public static interface ThrowingFunction<T, R> {
        R apply(T value) throws Exception;
    }

    @FunctionalInterface
    public static interface ThrowingBiFunction<T, U, R> {
        R apply(T first, U second) throws Exception;
    }

    @FunctionalInterface
    public static interface ThrowingPredicate<T> {
        boolean test(T value) throws Exception;
    }

    @FunctionalInterface
    public static interface ThrowingUnaryOperator<T> {
        T apply(T value) throws Exception;
    }
}
