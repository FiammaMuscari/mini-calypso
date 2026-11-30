package minicalypso.core.persistence;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/** Historial de ejecuciones de tareas programadas (tabla task_execution). */
public final class TaskExecutionDao {

    public record Execution(String taskName, LocalDate valDate, boolean success, String summary) {}

    private final Database db;

    public TaskExecutionDao(Database db) {
        this.db = db;
    }

    public void record(String taskName, LocalDate valDate, boolean success, String summary) {
        String s = summary.length() > 500 ? summary.substring(0, 500) : summary;
        db.update("INSERT INTO task_execution (task_name, val_date, success, summary) VALUES (?, ?, ?, ?)", ps -> {
            ps.setString(1, taskName);
            ps.setDate(2, Date.valueOf(valDate));
            ps.setBoolean(3, success);
            ps.setString(4, s);
        });
    }

    public List<Execution> findAll() {
        return db.query("SELECT task_name, val_date, success, summary FROM task_execution ORDER BY execution_id",
                rs -> new Execution(rs.getString("task_name"), rs.getDate("val_date").toLocalDate(),
                        rs.getBoolean("success"), rs.getString("summary")));
    }
}
