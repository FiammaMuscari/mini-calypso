package customx.scheduling;

/** Acceso a detalles internos de la tarea CSV para los tests. */
public final class TradeCsvReportTaskTestSupport {
    private TradeCsvReportTaskTestSupport() {}

    public static String header() {
        return TradeCsvReportTask.HEADER;
    }
}
