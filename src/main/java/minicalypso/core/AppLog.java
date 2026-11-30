package minicalypso.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Log central de la aplicacion. En Calypso real cada engine y cada proceso
 * escribe su propio log (y es lo primero que se mira cuando algo se traba).
 * Aca todo va a un solo lugar para poder verlo en la consola y en el dashboard.
 */
public final class AppLog {
    private static final int MAX_LINES = 400;
    private static final Deque<String> LINES = new ArrayDeque<>();
    private static boolean echo = true;

    private AppLog() {}

    public static synchronized void log(String source, String message) {
        String line = "[" + source + "] " + message;
        LINES.addLast(line);
        while (LINES.size() > MAX_LINES) {
            LINES.removeFirst();
        }
        if (echo) {
            System.out.println("  " + line);
        }
    }

    public static synchronized List<String> lines() {
        return new ArrayList<>(LINES);
    }

    public static synchronized void clear() {
        LINES.clear();
    }

    public static void setEcho(boolean value) {
        echo = value;
    }
}
