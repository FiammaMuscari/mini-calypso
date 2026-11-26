package minicalypso;

import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.engine.MessageEngine;
import minicalypso.engine.TransferEngine;
import minicalypso.refdata.SDI;
import minicalypso.scheduling.EODPositionReportTask;
import minicalypso.service.DSConnection;
import minicalypso.workflow.WorkflowEngine;
import minicalypso.workflow.rule.CheckLimitTradeRule;
import minicalypso.workflow.rule.CheckSDITradeRule;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Recorrido completo del ciclo de vida de un trade, al estilo Calypso:
 *
 *   1. Configuracion: datos de referencia (SDIs) y workflow con reglas
 *   2. Arrancan los engines (se suscriben a eventos)
 *   3. Front office carga trades (accion NEW)
 *   4. Middle/back office los verifica (accion VERIFY) -> corren las reglas
 *   5. Los engines reaccionan: transfers y confirmaciones
 *   6. Cancelacion de un trade
 *   7. Batch de fin de dia (Scheduled Task)
 */
public class Main {

    public static void main(String[] args) {
        DSConnection ds = DSConnection.getDefault();
        LocalDate today = LocalDate.of(2026, 11, 26);
        LocalDate t2 = today.plusDays(2);

        title("1. Configuracion: SDIs y workflow");
        ds.saveSDI(new SDI("BANCO_NORTE", "USD", "SWIFT", "US-ACC-001"));
        ds.saveSDI(new SDI("BANCO_NORTE", "EUR", "SWIFT", "EU-ACC-001"));
        ds.saveSDI(new SDI("FONDO_SUR", "USD", "SWIFT", "US-ACC-777"));
        // BANCO_ESTE no tiene SDI a proposito

        WorkflowEngine wf = ds.getWorkflow();
        wf.addTransition(Status.NONE, Status.NEW, Status.PENDING);
        wf.addTransition(Status.PENDING, Status.VERIFY, Status.VERIFIED,
                new CheckSDITradeRule(), new CheckLimitTradeRule(5_000_000));
        wf.addTransition(Status.VERIFIED, Status.CANCEL, Status.CANCELED);
        wf.addTransition(Status.PENDING, Status.CANCEL, Status.CANCELED);
        System.out.println("  NONE     --NEW-->    PENDING");
        System.out.println("  PENDING  --VERIFY--> VERIFIED   (reglas: CheckSDI, CheckLimit)");
        System.out.println("  VERIFIED --CANCEL--> CANCELED");
        System.out.println("  PENDING  --CANCEL--> CANCELED");

        title("2. Arrancan los engines");
        new TransferEngine().start();
        new MessageEngine().start();

        title("3. Front office carga trades (NEW)");
        Trade bond = new Trade("Bond", "BANCO_NORTE", "TRADING_BA", "USD", 1_000_000, 98.5 / 100, t2);
        Trade fx = new Trade("FX", "FONDO_SUR", "TRADING_BA", "USD", 2_000_000, 1.0, t2);
        Trade noSdi = new Trade("Bond", "BANCO_ESTE", "TRADING_BA", "USD", 500_000, 1.01, t2);
        Trade big = new Trade("Bond", "BANCO_NORTE", "TRADING_BA", "EUR", 8_000_000, 1.0, t2);
        for (Trade t : new Trade[]{bond, fx, noSdi, big}) {
            save(t, Status.NEW);
        }

        title("4 y 5. Verificacion (VERIFY): corren las reglas y reaccionan los engines");
        save(bond, Status.VERIFY);
        save(fx, Status.VERIFY);
        save(noSdi, Status.VERIFY);   // falla: sin SDI
        save(big, Status.VERIFY);     // falla: supera el limite sin Approver

        System.out.println();
        System.out.println("  -> Un supervisor aprueba el trade grande y se reintenta:");
        big.addKeyword("Approver", "jefa.de.mesa");
        save(big, Status.VERIFY);

        title("6. Cancelacion");
        save(fx, Status.CANCEL);
        save(fx, Status.VERIFY);      // falla: no hay transicion CANCELED --VERIFY-->

        title("7. Scheduled Task de fin de dia");
        EODPositionReportTask eod = new EODPositionReportTask();
        eod.setAttribute("BOOK", "TRADING_BA");
        eod.process(today);

        title("Estado final");
        System.out.println("  Trades:");
        ds.getTrades().forEach(t -> System.out.println("    " + t));
        System.out.println("  Transfers:");
        ds.getAllTransfers().forEach(t -> System.out.println("    " + t));
        System.out.println("  Messages:");
        ds.getAllMessages().forEach(m -> System.out.println("    " + m));
    }

    private static void save(Trade trade, String action) {
        List<String> errors = new ArrayList<>();
        boolean ok = DSConnection.getDefault().saveTrade(trade, action, errors);
        if (!ok) {
            System.out.printf("  [RECHAZADO] Trade %d accion %s:%n", trade.getId(), action);
            errors.forEach(e -> System.out.println("      - " + e));
        }
    }

    private static void title(String text) {
        System.out.println();
        System.out.println("=== " + text + " ===");
    }
}
