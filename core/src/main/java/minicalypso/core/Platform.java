package minicalypso.core;

import minicalypso.core.domain.Action;
import minicalypso.core.domain.Trade;
import minicalypso.core.engine.EngineManager;
import minicalypso.core.event.EventBus;
import minicalypso.core.event.PSEvent;
import minicalypso.core.extension.DomainValues;
import minicalypso.core.extension.ExtensionLoader;
import minicalypso.core.persistence.Database;
import minicalypso.core.persistence.EventDao;
import minicalypso.core.persistence.PostingDao;
import minicalypso.core.persistence.ReferenceDao;
import minicalypso.core.persistence.TaskExecutionDao;
import minicalypso.core.persistence.TradeDao;
import minicalypso.core.persistence.TransferDao;
import minicalypso.core.scheduling.TaskResult;
import minicalypso.core.scheduling.TaskScheduler;
import minicalypso.core.workflow.WorkflowEngine;
import minicalypso.core.workflow.WorkflowResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Arma la plataforma: base de datos, bus de eventos, engines, workflow y
 * scheduler. Es el punto de entrada para usar el core.
 *
 *   try (Platform p = Platform.start()) {
 *       WorkflowResult r = p.enter(trade);
 *       p.apply(r.trade().getId(), Action.VERIFY);
 *       p.runScheduledTasks(fecha);
 *   }
 */
public final class Platform implements AutoCloseable {
    private final Services services;
    private final WorkflowEngine workflow;
    private final EngineManager engines;
    private final TaskScheduler scheduler;

    private Platform(Services services) {
        this.services = services;
        services.eventBus().subscribe(PSEvent.class, "EventLog", services.events()::save);
        this.engines = new EngineManager(services);
        this.workflow = new WorkflowEngine(services);
        this.scheduler = new TaskScheduler(services);
    }

    /** Plataforma con la configuracion del classpath y una base H2 en memoria nueva. */
    public static Platform start() {
        return start(DomainValues.load());
    }

    public static Platform start(DomainValues domainValues) {
        return start(domainValues, "jdbc:h2:mem:minicalypso-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
    }

    public static Platform start(DomainValues domainValues, String jdbcUrl) {
        Database db = new Database(jdbcUrl);
        db.runScript("schema.sql", true);
        db.runScript("refdata.sql", false);
        ReferenceDao reference = new ReferenceDao(db);
        Services services = new Services(domainValues, db, reference, new TradeDao(db, reference), new TransferDao(db),
                new PostingDao(db), new EventDao(db), new TaskExecutionDao(db), new EventBus(), new ExtensionLoader());
        return new Platform(services);
    }

    /** Carga un trade nuevo (accion NEW). */
    public WorkflowResult enter(Trade trade) {
        if (trade.getId() != 0) {
            throw new IllegalArgumentException("Un trade nuevo no tiene id");
        }
        return workflow.apply(trade, Action.NEW);
    }

    /** Aplica una accion sin cambios en el trade (VERIFY, CANCEL). */
    public WorkflowResult apply(long tradeId, Action action) {
        return workflow.apply(find(tradeId), action);
    }

    /** Corrige cantidad, precio y fecha de liquidacion (accion AMEND). */
    public WorkflowResult amend(long tradeId, BigDecimal quantity, BigDecimal price, LocalDate settleDate) {
        Trade t = find(tradeId);
        t.amend(quantity, price, settleDate);
        return workflow.apply(t, Action.AMEND);
    }

    public TaskResult runTask(String name, LocalDate valDate) {
        return scheduler.run(name, valDate);
    }

    public List<TaskResult> runScheduledTasks(LocalDate valDate) {
        return scheduler.runAll(valDate);
    }

    public Trade find(long tradeId) {
        return services.trades().find(tradeId).orElseThrow(() -> new NoSuchElementException("No existe el trade " + tradeId));
    }

    public Services services() { return services; }
    public WorkflowEngine workflow() { return workflow; }
    public TaskScheduler scheduler() { return scheduler; }
    public List<String> engineNames() { return engines.names(); }
    public ExtensionLoader extensions() { return services.extensions(); }

    @Override
    public void close() {
        services.database().shutdown();
    }
}
