package customx;

import minicalypso.core.Platform;
import minicalypso.core.bo.Posting;
import minicalypso.core.domain.Action;
import minicalypso.core.domain.Bond;
import minicalypso.core.domain.Direction;
import minicalypso.core.domain.FXSpot;
import minicalypso.core.domain.Trade;
import minicalypso.core.persistence.PostingDao.AccountBalance;
import minicalypso.core.scheduling.TaskResult;
import minicalypso.core.workflow.WorkflowResult;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Demo por consola: la plataforma con las extensiones del banco.
 * Correr con: mvn -q install -DskipTests && mvn -q -pl custom exec:java
 */
public final class DemoMain {
    static final LocalDate TRADE_DATE = LocalDate.of(2026, 11, 30);
    static final LocalDate SETTLE_DATE = LocalDate.of(2026, 12, 2);

    private DemoMain() {}

    public static void main(String[] args) {
        run(System.out);
    }

    public static void run(PrintStream out) {
        try (Platform p = Platform.start()) {
            out.println("== Mini Calypso: core + customizaciones del banco ==");
            out.println("Engines: " + p.engineNames());

            Bond bond = p.services().reference().findBond("AR0000000001").orElseThrow();
            FXSpot usdArs = new FXSpot("USD", "ARS");

            out.println();
            out.println("1) Compra de bono y verificacion");
            long bondId = show(out, p.enter(new Trade(bond, "BANCO_CORRESPONSAL", "TESORERIA", Direction.BUY,
                    new BigDecimal("100000"), new BigDecimal("98.50"), TRADE_DATE, SETTLE_DATE)));
            show(out, p.apply(bondId, Action.VERIFY));

            out.println();
            out.println("2) Compra de USD 250.000 para un importador");
            long fx1 = show(out, p.enter(new Trade(usdArs, "IMPORTADORA_DEL_SUR", "PYMES", Direction.BUY,
                    new BigDecimal("250000"), new BigDecimal("1050"), TRADE_DATE, SETTLE_DATE)));
            show(out, p.apply(fx1, Action.VERIFY));

            out.println();
            out.println("3) Otra compra de USD 2.000.000: la regla CheckLimit del banco la frena");
            long fx2 = show(out, p.enter(new Trade(usdArs, "IMPORTADORA_DEL_SUR", "PYMES", Direction.BUY,
                    new BigDecimal("2000000"), new BigDecimal("1050"), TRADE_DATE, SETTLE_DATE)));
            show(out, p.apply(fx2, Action.VERIFY));
            out.println("   Se corrige a USD 500.000 (AMEND) y se vuelve a verificar");
            show(out, p.amend(fx2, new BigDecimal("500000"), new BigDecimal("1050"), SETTLE_DATE));
            show(out, p.apply(fx2, Action.VERIFY));

            out.println();
            out.println("4) Venta de bono cargada por error y cancelada");
            long sell = show(out, p.enter(new Trade(bond, "BANCO_CORRESPONSAL", "TESORERIA", Direction.SELL,
                    new BigDecimal("20000"), new BigDecimal("99"), TRADE_DATE, SETTLE_DATE)));
            show(out, p.apply(sell, Action.CANCEL));

            out.println();
            out.println("5) Batch del " + SETTLE_DATE + " (tareas configuradas en domain values)");
            for (TaskResult r : p.runScheduledTasks(SETTLE_DATE)) {
                out.println("   " + r.taskName() + " -> " + r.summary());
            }

            out.println();
            out.println("Asientos:");
            for (Posting ps : p.services().postings().findAll()) {
                out.println("   " + ps + " (" + ps.getRuleName() + ")");
            }
            out.println("Balance de sumas y saldos:");
            for (AccountBalance b : p.services().postings().trialBalance()) {
                out.println("   " + b.currency() + " " + b.account() + ": " + b.balance().toPlainString());
            }

            out.println();
            out.println("Que clase resolvio cada extension:");
            for (Map.Entry<String, String> e : p.extensions().resolutions().entrySet()) {
                out.println("   " + e.getKey() + " -> " + e.getValue());
            }
        }
    }

    private static long show(PrintStream out, WorkflowResult r) {
        out.println("   " + (r.accepted() ? "OK   " : "RECHAZADO ") + r.trade()
                + (r.messages().isEmpty() ? "" : " " + r.messages()));
        return r.trade().getId();
    }
}
