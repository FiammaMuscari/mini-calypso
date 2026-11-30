package minicalypso.core.workflow;

import minicalypso.core.Services;
import minicalypso.core.domain.Action;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.event.TradeEvent;
import minicalypso.core.extension.Area;
import minicalypso.core.extension.DomainValues;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Aplica acciones a los trades segun las transiciones configuradas.
 *
 * Configuracion (domain values):
 *   workflow.transitions    = NONE:NEW:PENDING, PENDING:VERIFY:VERIFIED, ...
 *   workflow.PENDING.VERIFY = CheckCounterparty,CheckSettleDate,CheckLimit
 *
 * Cada nombre de regla se resuelve con el ExtensionLoader: si el banco tiene
 * customx.workflow.CheckLimitRule, se usa esa; si no, la del core.
 */
public final class WorkflowEngine {
    private final Services services;
    private final List<WorkflowTransition> transitions = new ArrayList<>();
    private final Map<String, WorkflowRule> rules = new ConcurrentHashMap<>();

    public WorkflowEngine(Services services) {
        this.services = services;
        DomainValues dv = services.domainValues();
        for (String t : dv.list("workflow.transitions")) {
            String[] parts = t.split(":");
            List<String> ruleNames = parts.length == 3 ? dv.list("workflow." + parts[0].trim() + "." + parts[1].trim())
                    : List.of();
            WorkflowTransition transition = WorkflowTransition.parse(t, ruleNames);
            transitions.add(transition);
            for (String rule : transition.rules()) {
                rule(rule); // resuelve todo al arrancar: si falta una clase, falla ya y no en produccion
            }
        }
    }

    public List<WorkflowTransition> transitions() {
        return List.copyOf(transitions);
    }

    public Optional<WorkflowTransition> find(TradeStatus from, Action action) {
        return transitions.stream().filter(t -> t.from() == from && t.action() == action).findFirst();
    }

    /**
     * Aplica una accion. Si alguna regla falla, no se guarda nada.
     *
     * @param proposed el trade con los cambios propuestos (en NEW, uno sin id)
     */
    public synchronized WorkflowResult apply(Trade proposed, Action action) {
        Trade candidate = proposed.copy();
        Trade old = candidate.getId() == 0 ? null
                : services.trades().find(candidate.getId()).orElseThrow(
                        () -> new IllegalArgumentException("No existe el trade " + candidate.getId()));
        TradeStatus from = old == null ? TradeStatus.NONE : old.getStatus();
        List<String> messages = new ArrayList<>();

        Optional<WorkflowTransition> transition = find(from, action);
        if (transition.isEmpty()) {
            messages.add("La accion " + action + " no esta permitida desde " + from);
            return WorkflowResult.rejected(old == null ? candidate : old, messages);
        }
        WorkflowTransition tr = transition.get();

        boolean ok = true;
        for (String name : tr.rules()) {
            if (!rule(name).check(candidate, old, new RuleContext(name, action, services), messages)) {
                ok = false;
            }
        }
        if (!ok) {
            return WorkflowResult.rejected(old == null ? candidate : old, messages);
        }
        for (String name : tr.rules()) {
            rule(name).update(candidate, old, new RuleContext(name, action, services));
        }

        candidate.setStatus(tr.to());
        candidate.setVersion(old == null ? 1 : old.getVersion() + 1);
        services.trades().save(candidate);
        services.eventBus().publish(new TradeEvent(candidate, action, from, tr.to()));
        return WorkflowResult.accepted(candidate.copy(), messages);
    }

    private WorkflowRule rule(String name) {
        return rules.computeIfAbsent(name, n -> services.extensions().newInstance(Area.WORKFLOW, n, WorkflowRule.class));
    }
}
