package customx.scheduling;

import minicalypso.core.domain.Trade;
import minicalypso.core.scheduling.ScheduledTask;
import minicalypso.core.scheduling.TaskContext;
import minicalypso.core.scheduling.TaskResult;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tarea del banco: exporta los trades a un CSV.
 *
 * Atributos (task.TradeCsvReport.*):
 *   OUTPUT_FILE  obligatorio: ruta del archivo
 *   STATUSES     opcional: estados a incluir, separados por coma (por defecto todos)
 */
public class TradeCsvReportTask extends ScheduledTask {
    static final String HEADER = "val_date,trade_id,version,status,product_type,product_key,counterparty,book,"
            + "direction,quantity,price,currency,cash_amount,trade_date,settle_date";

    @Override
    public List<String> getRequiredAttributes() {
        return List.of("OUTPUT_FILE");
    }

    @Override
    public String getTaskInformation() {
        return "Exporta los trades a un archivo CSV";
    }

    @Override
    protected TaskResult process(TaskContext ctx) throws IOException {
        Path out = Path.of(getAttribute("OUTPUT_FILE"));
        Set<String> statuses = Arrays.stream(getAttribute("STATUSES", "").split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        List<Trade> trades = ctx.services().trades().findAll().stream()
                .filter(t -> statuses.isEmpty() || statuses.contains(t.getStatus().name()))
                .collect(Collectors.toList());

        if (out.toAbsolutePath().getParent() != null) {
            Files.createDirectories(out.toAbsolutePath().getParent());
        }
        try (BufferedWriter w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            w.write(HEADER);
            w.newLine();
            for (Trade t : trades) {
                w.write(String.join(",",
                        ctx.valDate().toString(),
                        Long.toString(t.getId()),
                        Integer.toString(t.getVersion()),
                        t.getStatus().name(),
                        text(t.getProduct().getType()),
                        text(t.getProduct().getKey()),
                        text(t.getCounterparty()),
                        text(t.getBook()),
                        t.getDirection().name(),
                        t.getQuantity().toPlainString(),
                        t.getPrice().stripTrailingZeros().toPlainString(),
                        t.getCurrency(),
                        t.cashAmount().toPlainString(),
                        t.getTradeDate().toString(),
                        t.getSettleDate().toString()));
                w.newLine();
            }
        }
        // solo el nombre del archivo: la ruta del servidor no se muestra
        return TaskResult.ok(getName(), List.of(trades.size() + " trades exportados a " + out.getFileName()));
    }

    /**
     * Campo de texto seguro para CSV: lo entrecomilla si hace falta y evita que
     * una planilla lo interprete como formula (inyeccion de formulas en CSV).
     */
    static String text(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
