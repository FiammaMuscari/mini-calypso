package minicalypso.core.scheduling;

import minicalypso.core.Services;
import minicalypso.core.extension.Area;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Corre las tareas configuradas en "scheduled.tasks", en ese orden (como el
 * batch de fin de dia). Cada tarea se crea con el ExtensionLoader, se
 * configura con sus atributos y su resultado queda en task_execution.
 */
public final class TaskScheduler {
    private final Services services;

    public TaskScheduler(Services services) {
        this.services = services;
        for (String name : taskNames()) {
            create(name); // valida al arrancar que todas las tareas configuradas existan
        }
    }

    public List<String> taskNames() {
        return services.domainValues().list("scheduled.tasks");
    }

    public ScheduledTask create(String name) {
        ScheduledTask task = services.extensions().newInstance(Area.SCHEDULING, name, ScheduledTask.class);
        task.configure(name, services.domainValues().withPrefix("task." + name + "."));
        return task;
    }

    /** Corre una tarea. Solo se pueden correr las que estan configuradas. */
    public TaskResult run(String name, LocalDate valDate) {
        TaskResult result;
        if (!taskNames().contains(name)) {
            result = TaskResult.failed(name, "La tarea no esta configurada en scheduled.tasks");
        } else {
            result = create(name).execute(new TaskContext(valDate, services));
        }
        services.taskExecutions().record(name, valDate, result.success(), result.summary());
        return result;
    }

    /** Corre todas las tareas configuradas para una fecha. */
    public List<TaskResult> runAll(LocalDate valDate) {
        List<TaskResult> results = new ArrayList<>();
        for (String name : taskNames()) {
            results.add(run(name, valDate));
        }
        return results;
    }
}
