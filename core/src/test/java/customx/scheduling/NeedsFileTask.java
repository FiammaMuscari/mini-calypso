package customx.scheduling;

import minicalypso.core.scheduling.ScheduledTask;
import minicalypso.core.scheduling.TaskContext;
import minicalypso.core.scheduling.TaskResult;

import java.util.List;

/** Tarea de prueba: exige el atributo FILE y, si esta, falla a proposito. */
public class NeedsFileTask extends ScheduledTask {
    @Override
    public List<String> getRequiredAttributes() {
        return List.of("FILE");
    }

    @Override
    public String getTaskInformation() {
        return "Tarea de prueba";
    }

    @Override
    protected TaskResult process(TaskContext ctx) {
        throw new IllegalStateException("fallo a proposito");
    }
}
