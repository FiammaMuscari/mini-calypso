package minicalypso.core.scheduling.tasks;

import minicalypso.core.persistence.TradeDao.Position;
import minicalypso.core.scheduling.ScheduledTask;
import minicalypso.core.scheduling.TaskContext;
import minicalypso.core.scheduling.TaskResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Reporte de posiciones: compras menos ventas de trades verificados, por libro
 * y producto. Atributo opcional BOOK para filtrar un libro.
 */
public class PositionReportTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Posicion neta por libro y producto (trades verificados)";
    }

    @Override
    protected TaskResult process(TaskContext ctx) {
        String book = getAttribute("BOOK");
        List<String> lines = new ArrayList<>();
        for (Position p : ctx.services().trades().positions()) {
            if (book == null || book.isBlank() || book.equals(p.book())) {
                lines.add(p.book() + " " + p.productType() + " " + p.productKey() + ": " + p.quantity().toPlainString());
            }
        }
        if (lines.isEmpty()) {
            lines.add("Sin posiciones");
        }
        return TaskResult.ok(getName(), lines);
    }
}
