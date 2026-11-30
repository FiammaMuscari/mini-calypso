package minicalypso.app;

import minicalypso.core.AppLog;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;
import minicalypso.refdata.SDI;
import minicalypso.scheduling.ExposureReportTask;
import minicalypso.scheduling.ImportTradesTask;
import minicalypso.scheduling.MarkToMarketTask;
import minicalypso.scheduling.MaturityTask;
import minicalypso.scheduling.NettingTask;
import minicalypso.scheduling.ScheduledTask;
import minicalypso.scheduling.SettlementTask;
import minicalypso.service.DSConnection;
import minicalypso.sme.TradeFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Las operaciones que hace la gente de mesa, back office y operaciones.
 * Las usan el demo de consola, el dashboard web y los tests.
 */
public final class Operations {
    public static final String CSV_FILE = "data/trades.csv";
    public static final List<String> TASKS = Arrays.asList("MTM", "NETTING", "SETTLEMENT", "MATURITY", "EXPOSURE", "IMPORT");

    private Operations() {}

    /** Keyword con el usuario que cargo el trade. */
    public static final String ENTERED_BY = "EnteredBy";

    /** Un supervisor aprueba un trade grande (control four-eyes). */
    public static String approve(long tradeId, String approver) {
        Trade t = DSConnection.getDefault().getTrade(tradeId);
        if (t == null) {
            return "No existe el trade " + tradeId;
        }
        if (approver.equals(t.getKeyword(ENTERED_BY))) {
            AppLog.log("Supervisor", "Aprobacion rechazada: " + approver + " cargo el trade " + tradeId);
            return "No se puede aprobar: quien carga una operacion no puede aprobarla (control de cuatro ojos).";
        }
        t.addKeyword("Approver", approver);
        AppLog.log("Supervisor", approver + " aprobo el trade " + tradeId);
        return "Trade " + tradeId + " aprobado por " + approver + ". Ahora se puede verificar (VERIFY).";
    }

    /** Back office carga la SDI que faltaba. */
    public static String addSdi(String counterparty, String ccy) {
        DSConnection ds = DSConnection.getDefault();
        if (ds.findSDI(counterparty, ccy).isPresent()) {
            return counterparty + " ya tiene SDI en " + ccy;
        }
        String method = "ARS".equals(ccy) ? "TRANSFERENCIA_LOCAL" : "SWIFT";
        String account = ("ARS".equals(ccy) ? "CBU-" : ccy + "-") + counterparty;
        ds.saveSDI(new SDI(counterparty, ccy, method, account));
        AppLog.log("BackOffice", "SDI cargada: " + counterparty + " " + ccy + " via " + method);
        return "SDI " + ccy + " cargada para " + counterparty + ". Ahora se puede verificar (VERIFY).";
    }

    public static String applyAction(long tradeId, String action) {
        return applyAction(tradeId, action, null);
    }

    /** Igual, pero registra quien lo hace: el que cargo el trade no puede verificarlo. */
    public static String applyAction(long tradeId, String action, String user) {
        DSConnection ds = DSConnection.getDefault();
        Trade t = ds.getTrade(tradeId);
        if (t == null) {
            return "No existe el trade " + tradeId;
        }
        if (user != null && Status.VERIFY.equals(action) && user.equals(t.getKeyword(ENTERED_BY))) {
            AppLog.log("Workflow", "VERIFY rechazado: " + user + " cargo el trade " + tradeId);
            return "No se puede verificar: quien carga una operacion no puede verificarla (control de cuatro ojos).";
        }
        List<String> errors = ds.applyAction(t, action);
        return errors.isEmpty()
                ? "Trade " + tradeId + " -> " + t.getStatus()
                : "Trade " + tradeId + " " + action + " rechazado: " + String.join(" | ", errors);
    }

    /** Todos los VERIFIED pasan a CONFIRMED (los clientes firmaron la confirmacion). */
    public static String confirmAll() {
        DSConnection ds = DSConnection.getDefault();
        int n = 0;
        for (Trade t : ds.getTrades()) {
            if (Status.VERIFIED.equals(t.getStatus()) && ds.applyAction(t, Status.CONFIRM).isEmpty()) {
                n++;
            }
        }
        return n + " trades confirmados por los clientes";
    }

    /** Verifica todos los trades PENDING (por ejemplo, despues de importar el CSV). */
    public static String verifyAllPending() {
        DSConnection ds = DSConnection.getDefault();
        int ok = 0;
        int rejected = 0;
        for (Trade t : ds.getTrades()) {
            if (Status.PENDING.equals(t.getStatus())) {
                if (ds.applyAction(t, Status.VERIFY).isEmpty()) {
                    ok++;
                } else {
                    rejected++;
                }
            }
        }
        return ok + " verificados, " + rejected + " siguen PENDING (ver el log para el motivo)";
    }

    /** Shock de mercado: el peso se devalua (o aprecia) un porcentaje y se revalua todo. */
    public static String shockArs(double percent) {
        DSConnection ds = DSConnection.getDefault();
        PricingEnv env = ds.getPricingEnv();
        double before = env.getUnitsPerUsd("ARS");
        double after = TradeFactory.round2(before * (1 + percent / 100.0));
        env.setSpot("ARS", after);
        AppLog.log("Mercado", String.format("Shock ARS %+.1f%%: USD/ARS %,.2f -> %,.2f", percent, before, after));
        new MarkToMarketTask().process(ds.getValDate());
        return String.format("USD/ARS paso de %,.2f a %,.2f y se revaluo la cartera", before, after);
    }

    public static String runTask(String name) {
        DSConnection ds = DSConnection.getDefault();
        LocalDate today = ds.getValDate();
        ScheduledTask task;
        switch (name) {
            case "MTM": task = new MarkToMarketTask(); break;
            case "NETTING": task = new NettingTask(); break;
            case "SETTLEMENT": task = new SettlementTask(); break;
            case "MATURITY": task = new MaturityTask(); break;
            case "EXPOSURE": task = new ExposureReportTask(); break;
            case "IMPORT":
                task = new ImportTradesTask();
                task.setAttribute("FILE", CSV_FILE);
                break;
            default:
                return "Tarea desconocida: " + name;
        }
        boolean ok = task.process(today);
        return task.getName() + (ok ? " termino OK" : " termino con errores") + " (ver el log)";
    }

    /**
     * Cierre del dia: valuacion, netting, liquidacion y vencimientos, y despues
     * pasa al dia siguiente. Es el orden tipico de un batch EOD.
     */
    public static String endOfDay(int days) {
        DSConnection ds = DSConnection.getDefault();
        LocalDate from = ds.getValDate();
        for (int i = 0; i < days; i++) {
            LocalDate d = ds.getValDate();
            AppLog.log("EOD", "=== Cierre del " + d + " ===");
            new MarkToMarketTask().process(d);
            new NettingTask().process(d);
            new SettlementTask().process(d);
            new MaturityTask().process(d);
            ds.setValDate(d.plusDays(1));
        }
        AppLog.log("EOD", "Nueva fecha valor " + ds.getValDate());
        return days + " cierre(s) corridos: " + from + " -> " + ds.getValDate();
    }

    public static List<String> taskDescriptions() {
        List<String> out = new ArrayList<>();
        out.add("MTM: " + new MarkToMarketTask().getTaskInformation());
        out.add("NETTING: " + new NettingTask().getTaskInformation());
        out.add("SETTLEMENT: " + new SettlementTask().getTaskInformation());
        out.add("MATURITY: " + new MaturityTask().getTaskInformation());
        out.add("EXPOSURE: " + new ExposureReportTask().getTaskInformation());
        out.add("IMPORT: " + new ImportTradesTask().getTaskInformation() + " (" + CSV_FILE + ")");
        return out;
    }
}
