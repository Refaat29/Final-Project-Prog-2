package hospital.model;

/** What every service method returns. Validation failures are results, not exceptions. */
public final class Result<T> {
    private final T value;
    private final String error;

    private Result(T value, String error) { this.value = value; this.error = error; }

    public static <T> Result<T> ok(T value) { return new Result<>(value, null); }
    public static <T> Result<T> fail(String why) { return new Result<>(null, why); }

    public boolean isOk() { return error == null; }
    public T value() { return value; }
    public String error() { return error; }
}
