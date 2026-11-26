package minicalypso.scheduling;

import minicalypso.core.AppLog;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Proceso batch. En Calypso real: com.calypso.tk.util.ScheduledTask
 *
 * Se usan para todo lo que corre a una hora fija: cierre de dia (EOD),
 * valuacion, netting, liquidacion, reportes, carga de archivos.
 * Se configuran con "atributos" (parametros) desde pantalla, y un
 * scheduler externo (Control-M, cron...) los ejecuta.
 */
public abstract class ScheduledTask {
    private final Map<String, String> attributes = new HashMap<>();

    public void setAttribute(String name, String value) { attributes.put(name, value); }

    public String getAttribute(String name) { return attributes.get(name); }

    public String getName() { return getClass().getSimpleName(); }

    public abstract String getTaskInformation();

    /** Devuelve true si termino bien. */
    public abstract boolean process(LocalDate valDate);

    protected void report(String message) {
        AppLog.log(getName(), message);
    }
}
