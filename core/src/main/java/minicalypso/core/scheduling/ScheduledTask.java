package minicalypso.core.scheduling;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tarea programada (batch). Cada tarea declara que atributos necesita; los
 * valores salen de domain values (task.NOMBRE.ATRIBUTO). execute() valida los
 * atributos, corre process() y nunca deja escapar una excepcion: devuelve un
 * resultado con error para que el scheduler siga con las demas.
 */
public abstract class ScheduledTask {
    private String name;
    private final Map<String, String> attributes = new LinkedHashMap<>();

    /** Lo llama el scheduler despues de crear la tarea por reflexion. */
    public final void configure(String name, Map<String, String> values) {
        this.name = name;
        attributes.clear();
        attributes.putAll(values);
    }

    public String getName() {
        return name;
    }

    public String getAttribute(String key) {
        return attributes.get(key);
    }

    public String getAttribute(String key, String defaultValue) {
        String v = attributes.get(key);
        return v == null || v.isBlank() ? defaultValue : v;
    }

    public Map<String, String> getAttributes() {
        return Collections.unmodifiableMap(attributes);
    }

    /** Atributos sin los cuales la tarea no puede correr. */
    public List<String> getRequiredAttributes() {
        return List.of();
    }

    /** Que hace la tarea, para mostrar en pantallas y logs. */
    public abstract String getTaskInformation();

    protected abstract TaskResult process(TaskContext ctx) throws Exception;

    public final TaskResult execute(TaskContext ctx) {
        List<String> missing = new ArrayList<>();
        for (String required : getRequiredAttributes()) {
            String v = getAttribute(required);
            if (v == null || v.isBlank()) {
                missing.add(required);
            }
        }
        if (!missing.isEmpty()) {
            return TaskResult.failed(name, "Faltan atributos: " + String.join(", ", missing));
        }
        try {
            return process(ctx);
        } catch (Exception e) {
            return TaskResult.failed(name, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
