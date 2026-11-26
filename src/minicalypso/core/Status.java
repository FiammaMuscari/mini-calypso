package minicalypso.core;

/**
 * Status y acciones del workflow. En Calypso real son las clases
 * com.calypso.tk.core.Status y com.calypso.tk.core.Action, y los valores
 * se configuran por pantalla (no estan fijos en el codigo).
 *
 * Idea clave: un workflow es  STATUS ACTUAL + ACCION  =>  STATUS NUEVO
 */
public final class Status {
    // Status
    public static final String NONE = "NONE";
    public static final String PENDING = "PENDING";
    public static final String VERIFIED = "VERIFIED";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String CANCELED = "CANCELED";
    public static final String MATURED = "MATURED";

    // Acciones
    public static final String NEW = "NEW";
    public static final String VERIFY = "VERIFY";
    public static final String CONFIRM = "CONFIRM";
    public static final String CANCEL = "CANCEL";
    public static final String MATURE = "MATURE";

    private Status() {}

    /** Un trade "vivo" genera riesgo y se valua todos los dias. */
    public static boolean isLive(String status) {
        return VERIFIED.equals(status) || CONFIRMED.equals(status);
    }
}
