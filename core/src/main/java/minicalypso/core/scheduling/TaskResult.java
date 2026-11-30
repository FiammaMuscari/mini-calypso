package minicalypso.core.scheduling;

import java.util.List;

/** Resultado de una ejecucion de tarea: si salio bien y las lineas de detalle. */
public record TaskResult(String taskName, boolean success, List<String> lines) {

    public static TaskResult ok(String taskName, List<String> lines) {
        return new TaskResult(taskName, true, List.copyOf(lines));
    }

    public static TaskResult failed(String taskName, String reason) {
        return new TaskResult(taskName, false, List.of(reason));
    }

    public String summary() {
        return (success ? "OK" : "ERROR") + ": " + String.join(" | ", lines);
    }
}
