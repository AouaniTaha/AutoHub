package tn.esprit.autoloc.garage.config;

/**
 * Carries the bearer token extracted from an AMQP message header for the
 * duration of a listener invocation, so Feign clients called while consuming an
 * event can forward the original caller's token.
 */
public final class AsyncTokenContext {

    private static final ThreadLocal<String> TOKEN = new ThreadLocal<>();

    private AsyncTokenContext() {
    }

    public static void set(String token) {
        if (token == null || token.isBlank()) {
            TOKEN.remove();
        } else {
            TOKEN.set(token.startsWith("Bearer ") ? token.substring(7) : token);
        }
    }

    public static String get() {
        return TOKEN.get();
    }

    public static void clear() {
        TOKEN.remove();
    }
}
