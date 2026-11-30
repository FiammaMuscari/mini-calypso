package minicalypso.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.ResultSetMetaData;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reportes de soporte y back office escritos en SQL sobre las tablas del book.
 * Son las consultas que se corren a mano cuando algo no cierra.
 */
@Service
public class ReportService {

    public record Definition(String id, String title, String purpose, String sql, boolean needsDate) {}

    public record Report(Definition definition, List<String> columns, List<List<Object>> rows) {
        private static final java.text.DecimalFormat MONEY = new java.text.DecimalFormat("#,##0.00",
                java.text.DecimalFormatSymbols.getInstance(new java.util.Locale("es", "AR")));

        /** Como se muestra un valor en pantalla: importes con formato argentino y fechas dd/MM/yyyy. */
        public String display(Object v) {
            if (v instanceof java.math.BigDecimal || v instanceof Double) {
                synchronized (MONEY) {
                    return MONEY.format(v);
                }
            }
            if (v instanceof java.sql.Date d) {
                return d.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            }
            return v == null ? "" : String.valueOf(v);
        }

        public boolean isNumber(Object v) {
            return v instanceof Number;
        }
    }

    private static final Map<String, Definition> REPORTS = new LinkedHashMap<>();

    static {
        add(new Definition("exposicion", "Exposicion por cliente",
                "Nominal vivo por cliente y moneda. Es lo que mira Riesgo contra el limite.",
                "SELECT t.counterparty AS cliente, le.name AS nombre, t.currency AS moneda,\n"
                        + "       COUNT(*) AS trades, SUM(t.notional) AS exposicion\n"
                        + "FROM trade t\n"
                        + "JOIN legal_entity le ON le.code = t.counterparty\n"
                        + "WHERE t.status IN ('VERIFIED', 'CONFIRMED') AND t.product_type <> 'TermDeposit'\n"
                        + "GROUP BY t.counterparty, le.name, t.currency\n"
                        + "ORDER BY t.counterparty, t.currency", false));
        add(new Definition("sin-transfers", "Trades verificados sin transferencias",
                "Si aparece algo aca, fallo el engine de transferencias: hay que reprocesar.",
                "SELECT t.trade_id, t.counterparty AS cliente, t.product_type AS producto, t.status\n"
                        + "FROM trade t\n"
                        + "LEFT JOIN bo_transfer x ON x.trade_id = t.trade_id\n"
                        + "WHERE t.status IN ('VERIFIED', 'CONFIRMED') AND x.transfer_id IS NULL\n"
                        + "ORDER BY t.trade_id", false));
        add(new Definition("vencidos", "Pagos vencidos sin liquidar",
                "Transferencias PENDING con fecha valor anterior a hoy: revisar el cierre, el netting o la SDI.",
                "SELECT transfer_id, trade_id, counterparty AS cliente, currency AS moneda, amount AS importe, value_date\n"
                        + "FROM bo_transfer\n"
                        + "WHERE status = 'PENDING' AND value_date < ?\n"
                        + "ORDER BY value_date, transfer_id", true));
        add(new Definition("neto", "Neto por cliente, moneda y fecha",
                "Lo que va a calcular la tarea de netting: varios pagos se convierten en uno.",
                "SELECT counterparty AS cliente, currency AS moneda, value_date,\n"
                        + "       SUM(CASE WHEN direction = 'RECEIVE' THEN amount ELSE -amount END) AS neto,\n"
                        + "       COUNT(*) AS cantidad\n"
                        + "FROM bo_transfer\n"
                        + "WHERE status = 'PENDING'\n"
                        + "GROUP BY counterparty, currency, value_date\n"
                        + "HAVING COUNT(*) > 1\n"
                        + "ORDER BY value_date, counterparty", false));
        add(new Definition("balance", "Balance de sumas y saldos",
                "Por cuenta y moneda. En partida doble, el total del debe es igual al del haber.",
                "SELECT cuenta, moneda, SUM(debe) AS debe, SUM(haber) AS haber, SUM(debe) - SUM(haber) AS saldo\n"
                        + "FROM (\n"
                        + "  SELECT debit_account AS cuenta, currency AS moneda, amount AS debe, 0 AS haber FROM bo_posting\n"
                        + "  UNION ALL\n"
                        + "  SELECT credit_account, currency, 0, amount FROM bo_posting\n"
                        + ") movimientos\n"
                        + "GROUP BY cuenta, moneda\n"
                        + "ORDER BY moneda, cuenta", false));
    }

    private static void add(Definition d) {
        REPORTS.put(d.id(), d);
    }

    private final JdbcTemplate jdbc;

    public ReportService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Definition> definitions() {
        return Collections.unmodifiableList(new ArrayList<>(REPORTS.values()));
    }

    /** Solo corre consultas de la lista: el usuario elige un id, nunca manda SQL. */
    @Transactional(readOnly = true)
    public Optional<Report> run(String id, LocalDate today) {
        Definition d = REPORTS.get(id);
        if (d == null) {
            return Optional.empty();
        }
        Object[] params = d.needsDate() ? new Object[]{Date.valueOf(today)} : new Object[0];
        ResultSetExtractor<Report> extractor = rs -> {
            ResultSetMetaData md = rs.getMetaData();
            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                columns.add(md.getColumnLabel(i).toLowerCase());
            }
            List<List<Object>> rows = new ArrayList<>();
            while (rs.next()) {
                List<Object> row = new ArrayList<>();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    row.add(rs.getObject(i));
                }
                rows.add(row);
            }
            return new Report(d, columns, rows);
        };
        return Optional.ofNullable(jdbc.query(d.sql(), extractor, params));
    }
}
