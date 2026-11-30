package minicalypso.core.scheduling.tasks;

import minicalypso.core.bo.Transfer;
import minicalypso.core.event.TransferEvent;
import minicalypso.core.scheduling.ScheduledTask;
import minicalypso.core.scheduling.TaskContext;
import minicalypso.core.scheduling.TaskResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Cierre del dia: liquida las transferencias pendientes con fecha valor hasta
 * hoy. Cada liquidacion publica un evento, y el AccountingEngine registra el
 * asiento del movimiento de plata.
 */
public class EndOfDayTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Liquida las transferencias pendientes con fecha valor hasta la fecha de proceso";
    }

    @Override
    protected TaskResult process(TaskContext ctx) {
        List<Transfer> due = ctx.services().transfers().findPendingUntil(ctx.valDate());
        for (Transfer t : due) {
            t.setStatus(Transfer.Status.SETTLED);
            ctx.services().transfers().save(t);
            ctx.services().eventBus().publish(new TransferEvent(t, Transfer.Status.PENDING, Transfer.Status.SETTLED));
        }
        List<String> lines = new ArrayList<>();
        lines.add(due.size() + " transferencias liquidadas al " + ctx.valDate());
        return TaskResult.ok(getName(), lines);
    }
}
