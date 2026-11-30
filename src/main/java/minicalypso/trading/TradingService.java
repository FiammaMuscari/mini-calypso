package minicalypso.trading;

import minicalypso.app.Bootstrap;
import minicalypso.app.DemoScript;
import minicalypso.app.Operations;
import minicalypso.audit.AuditService;
import minicalypso.bo.BOTransfer;
import minicalypso.core.AppLog;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.persistence.DomainStore;
import minicalypso.refdata.LegalEntity;
import minicalypso.refdata.SDI;
import minicalypso.service.DSConnection;
import minicalypso.sme.SmeScenarios;
import minicalypso.trading.Views.ActionResult;
import minicalypso.trading.Views.ClientRow;
import minicalypso.trading.Views.Dashboard;
import minicalypso.trading.Views.MessageRow;
import minicalypso.trading.Views.PostingRow;
import minicalypso.trading.Views.ScenarioRow;
import minicalypso.trading.Views.TradeRow;
import minicalypso.trading.Views.TransferRow;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Fachada de la logica de negocio (el modelo al estilo Calypso).
 *
 * Cada accion: verifica el rol (@PreAuthorize), valida los datos, corre en
 * exclusion mutua sobre el DSConnection, guarda el estado en la base y deja
 * registro en la auditoria. El usuario se toma de la sesion, nunca de un
 * parametro, para que el control de cuatro ojos no se pueda falsear.
 */
@Service
public class TradingService {
    public static final Set<String> TRADE_ACTIONS = Set.of(Status.VERIFY, Status.CONFIRM, Status.CANCEL);
    private static final String ANY_BACKOFFICE = "hasAnyRole('BACKOFFICE','ADMIN')";

    private final Object lock = new Object();
    private final DomainStore store;
    private final AuditService audit;

    public TradingService(DomainStore store, AuditService audit) {
        this.store = store;
        this.audit = audit;
    }

    /** Ambiente inicial: datos de referencia y, si se pide, las operaciones de ejemplo. */
    public void initialize(boolean withDemoData) {
        synchronized (lock) {
            AppLog.setEcho(false);
            Bootstrap.setup(businessDay());
            if (withDemoData) {
                for (SmeScenarios.Scenario s : SmeScenarios.all()) {
                    runScenarioAs("carga.inicial", s.id);
                }
            }
            store.sync(DSConnection.getDefault());
        }
    }

    // ---------- acciones ----------

    @PreAuthorize("hasAnyRole('OPERADOR','ADMIN')")
    public ActionResult runScenario(String scenarioId) {
        if (scenarioId == null || SmeScenarios.find(scenarioId) == null) {
            return reject("ESCENARIO", "Escenario inexistente");
        }
        return act("ESCENARIO", "id=" + scenarioId, () -> runScenarioAs(currentUser(), scenarioId));
    }

    @PreAuthorize("hasAnyRole('OPERADOR','BACKOFFICE','ADMIN')")
    public ActionResult tradeAction(long tradeId, String action) {
        String a = validate("TRADE_ACCION", () -> InvalidInputException.oneOf(action, TRADE_ACTIONS, "Accion"));
        requireTrade(tradeId);
        String user = currentUser();
        return act("TRADE_" + a, "trade=" + tradeId, () -> Operations.applyAction(tradeId, a, user));
    }

    @PreAuthorize("hasRole('SUPERVISOR')")
    public ActionResult approve(long tradeId) {
        requireTrade(tradeId);
        String user = currentUser();
        return act("APROBAR", "trade=" + tradeId, () -> Operations.approve(tradeId, user));
    }

    @PreAuthorize(ANY_BACKOFFICE)
    public ActionResult addSdi(String counterparty, String currency) {
        Set<String> codes = read(ds -> ds.getLegalEntities().stream().map(LegalEntity::getCode).collect(Collectors.toSet()));
        String cpty = validate("SDI", () -> InvalidInputException.oneOf(counterparty, codes, "Cliente"));
        String ccy = validate("SDI", () -> InvalidInputException.currency(currency));
        return act("SDI", "cliente=" + cpty + " moneda=" + ccy, () -> Operations.addSdi(cpty, ccy));
    }

    @PreAuthorize(ANY_BACKOFFICE)
    public ActionResult runTask(String name) {
        String task = validate("TAREA", () -> InvalidInputException.oneOf(name, Operations.TASKS, "Tarea"));
        return act("TAREA", "tarea=" + task, () -> Operations.runTask(task));
    }

    @PreAuthorize(ANY_BACKOFFICE)
    public ActionResult endOfDay(Integer days) {
        int n = validate("CIERRE", () -> InvalidInputException.intInRange(days, 1, 90, "Dias"));
        return act("CIERRE", "dias=" + n, () -> Operations.endOfDay(n));
    }

    @PreAuthorize(ANY_BACKOFFICE)
    public ActionResult verifyPending() {
        return act("VERIFICAR_PENDIENTES", "", Operations::verifyAllPending);
    }

    @PreAuthorize(ANY_BACKOFFICE)
    public ActionResult confirmAll() {
        return act("CONFIRMAR_TODOS", "", Operations::confirmAll);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public ActionResult shock(Integer percent) {
        int p = validate("ESTRES", () -> InvalidInputException.intInRange(percent, -50, 50, "Porcentaje"));
        return act("ESTRES", "pct=" + p, () -> Operations.shockArs(p));
    }

    @PreAuthorize("hasRole('ADMIN')")
    public ActionResult runFullDemo() {
        return act("DEMO", "", () -> {
            DemoScript.runFull();
            return "Demo completa: escenarios, rechazos resueltos, CSV importado, escenario de estres y cierres de un mes.";
        });
    }

    @PreAuthorize("hasRole('ADMIN')")
    public ActionResult reset() {
        return act("REINICIO", "", () -> {
            Bootstrap.setup(businessDay());
            return "Ambiente reiniciado";
        });
    }

    /** Fecha del sistema: hoy en Buenos Aires, o el lunes si hoy es fin de semana. */
    static LocalDate businessDay() {
        LocalDate d = LocalDate.now(java.time.ZoneId.of("America/Argentina/Buenos_Aires"));
        switch (d.getDayOfWeek()) {
            case SATURDAY: return d.plusDays(2);
            case SUNDAY: return d.plusDays(1);
            default: return d;
        }
    }

    // ---------- lecturas ----------

    @PreAuthorize("isAuthenticated()")
    public Dashboard dashboard() {
        return read(this::buildDashboard);
    }

    @PreAuthorize("isAuthenticated()")
    public List<TradeRow> trades() {
        return read(ds -> ds.getTrades().stream().map(t -> tradeRow(ds, t)).collect(Collectors.toList()));
    }

    @PreAuthorize("isAuthenticated()")
    public TradeRow trade(long id) {
        return read(ds -> {
            Trade t = ds.getTrade(id);
            if (t == null) {
                throw new NoSuchElementException("No existe el trade");
            }
            return tradeRow(ds, t);
        });
    }

    @PreAuthorize("isAuthenticated()")
    public List<TransferRow> transfers(long tradeId) {
        requireTrade(tradeId);
        return read(ds -> ds.getTransfers(tradeId).stream().map(TradingService::transferRow).collect(Collectors.toList()));
    }

    @PreAuthorize("isAuthenticated()")
    public LocalDate valDate() {
        return read(DSConnection::getValDate);
    }

    // ---------- internos ----------

    private String runScenarioAs(String user, String id) {
        DSConnection ds = DSConnection.getDefault();
        Set<Long> before = ds.getTrades().stream().map(Trade::getId).collect(Collectors.toSet());
        List<String> out = SmeScenarios.run(id);
        for (Trade t : ds.getTrades()) {
            if (!before.contains(t.getId())) {
                t.addKeyword(Operations.ENTERED_BY, user);
            }
        }
        return String.join("\n", out);
    }

    private ActionResult act(String action, String detail, Supplier<String> op) {
        String user = currentUser();
        String message;
        synchronized (lock) {
            message = op.get();
            store.sync(DSConnection.getDefault());
        }
        boolean ok = !(message.startsWith("No ") || message.contains("rechazado"));
        audit.record(user, action, (detail + " " + firstLine(message)).trim(), ok ? AuditService.OK : AuditService.REJECTED);
        return new ActionResult(ok, message);
    }

    private ActionResult reject(String action, String message) {
        audit.record(currentUser(), action, message, AuditService.REJECTED);
        throw new InvalidInputException(message);
    }

    private <T> T validate(String action, Supplier<T> check) {
        try {
            return check.get();
        } catch (InvalidInputException e) {
            audit.record(currentUser(), action, e.getMessage(), AuditService.REJECTED);
            throw e;
        }
    }

    private void requireTrade(long id) {
        if (read(ds -> ds.getTrade(id)) == null) {
            throw new NoSuchElementException("No existe el trade");
        }
    }

    private <T> T read(java.util.function.Function<DSConnection, T> f) {
        synchronized (lock) {
            return f.apply(DSConnection.getDefault());
        }
    }

    static String currentUser() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("Se necesita un usuario");
        }
        return a.getName();
    }

    private static String firstLine(String s) {
        int i = s.indexOf('\n');
        return i < 0 ? s : s.substring(0, i);
    }

    private Dashboard buildDashboard(DSConnection ds) {
        List<TradeRow> trades = ds.getTrades().stream().map(t -> tradeRow(ds, t)).collect(Collectors.toList());
        int live = (int) trades.stream().filter(t -> Status.isLive(t.status())).count();
        int pending = (int) trades.stream().filter(t -> Status.PENDING.equals(t.status())).count();
        double npv = trades.stream().filter(t -> Status.isLive(t.status()) && t.npvUsd() != null)
                .mapToDouble(TradeRow::npvUsd).sum();
        List<TransferRow> transfers = ds.getAllTransfers().stream().map(TradingService::transferRow)
                .sorted((a, b) -> a.valueDate().compareTo(b.valueDate())).collect(Collectors.toList());
        int pendingPayments = (int) transfers.stream().filter(x -> BOTransfer.PENDING.equals(x.status())).count();

        List<ClientRow> clients = new ArrayList<>();
        for (LegalEntity le : ds.getLegalEntities()) {
            double used = ds.exposureUsd(le.getCode());
            List<String> sdis = ds.getSDIs().stream().filter(s -> s.getCounterparty().equals(le.getCode()))
                    .map(s -> s.getCurrency() + " " + s.getMethod()).collect(Collectors.toList());
            clients.add(new ClientRow(le.getCode(), le.getName(), le.getSegment(), le.getCreditLimitUsd(), used,
                    le.getCreditLimitUsd() > 0 ? Math.min(100, used / le.getCreditLimitUsd() * 100) : 0, sdis));
        }
        List<MessageRow> messages = ds.getAllMessages().stream()
                .map(m -> new MessageRow(m.getId(), m.getTradeId(), m.getType(), m.getReceiver(), m.getStatus(), m.getBody()))
                .collect(Collectors.toList());
        Collections.reverse(messages);
        List<PostingRow> postings = ds.getPostings().stream()
                .map(p -> new PostingRow(p.getId(), p.getDate(), p.getDebitAccount(), p.getCreditAccount(), p.getCurrency(),
                        p.getAmount(), p.getDescription()))
                .collect(Collectors.toList());
        Collections.reverse(postings);
        List<ScenarioRow> scenarios = SmeScenarios.all().stream()
                .map(s -> new ScenarioRow(s.id, s.client, s.title, s.need, s.solution)).collect(Collectors.toList());
        List<String> log = new ArrayList<>(AppLog.lines());
        Collections.reverse(log);
        return new Dashboard(ds.getValDate(), ds.getPricingEnv().getUnitsPerUsd("ARS"), live, pending, pendingPayments, npv,
                trades, clients, transfers, messages, postings, scenarios, Operations.TASKS, Operations.taskDescriptions(),
                log.subList(0, Math.min(150, log.size())));
    }

    private static TradeRow tradeRow(DSConnection ds, Trade t) {
        List<String> actions = ds.getWorkflow().availableActions(t.getStatus()).stream()
                .filter(TRADE_ACTIONS::contains).collect(Collectors.toList());
        boolean needsApproval = Status.PENDING.equals(t.getStatus()) && t.getKeyword("Approver") == null
                && ds.getPricingEnv().toUsd(t.getNotional(), t.getCurrency()) > Bootstrap.APPROVAL_THRESHOLD_USD;
        List<String> missing = new ArrayList<>();
        if (Status.PENDING.equals(t.getStatus())) {
            for (String ccy : t.getProduct().getCurrencies()) {
                if (!ds.findSDI(t.getCounterparty(), ccy).isPresent()) {
                    missing.add(ccy);
                }
            }
        }
        Map<String, Double> m = ds.getMeasures(t.getId());
        return new TradeRow(t.getId(), t.getCounterparty(), t.getProduct().getType(), t.getProduct().describe(),
                t.getStatus(), t.getKeyword(Operations.ENTERED_BY), t.getKeyword("Approver"),
                m == null ? null : m.get("NPV_USD"), actions, needsApproval, missing);
    }

    private static TransferRow transferRow(BOTransfer x) {
        return new TransferRow(x.getId(), x.getTradeId(), x.getCounterparty(), x.getDirection(), x.getType(),
                x.getCurrency(), x.getAmount(), x.getValueDate(), x.getMethod(), x.getStatus());
    }

    /** Para mostrar las SDI en la API sin exponer el objeto de dominio. */
    static String sdiLabel(SDI s) {
        return s.getCurrency() + " " + s.getMethod();
    }
}
