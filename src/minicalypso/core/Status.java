package minicalypso.core;

/**
 * Status y acciones del workflow. En Calypso real son las clases
 * com.calypso.tk.core.Status y com.calypso.tk.core.Action, y los valores
 * se configuran por pantalla (no estan fijos en el codigo).
 *
 * Idea clave: un workflow es  STATUS ACTUAL + ACCION  =>  STATUS NUEVO
 */
public final class Status {
    public static final String NONE = "NONE";
    public static final String PENDING = "PENDING";
    public static final String VERIFIED = "VERIFIED";
    public static final String CANCELED = "CANCELED";

    // Acciones
    public static final String NEW = "NEW";
    public static final String VERIFY = "VERIFY";
    public static final String CANCEL = "CANCEL";

    private Status() {}
}
