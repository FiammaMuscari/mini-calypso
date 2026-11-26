package minicalypso.workflow;

import minicalypso.core.AppLog;
import minicalypso.core.Trade;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * El workflow: una tabla de transiciones.
 *
 *   (status actual, accion) -> (status nuevo, reglas a ejecutar)
 *
 * En Calypso real esta tabla se configura por pantalla (Workflow Configuration)
 * y puede variar por producto, por book, por contraparte, etc.
 */
public class WorkflowEngine {

    public static class Transition {
        final String fromStatus;
        final String action;
        final String toStatus;
        final List<WorkflowRule> rules;

        Transition(String fromStatus, String action, String toStatus, List<WorkflowRule> rules) {
            this.fromStatus = fromStatus;
            this.action = action;
            this.toStatus = toStatus;
            this.rules = rules;
        }

        public String getFromStatus() { return fromStatus; }
        public String getAction() { return action; }
        public String getToStatus() { return toStatus; }

        public List<String> getRuleNames() {
            List<String> names = new ArrayList<>();
            for (WorkflowRule r : rules) {
                names.add(r.getName());
            }
            return names;
        }
    }

    private final Map<String, Transition> transitions = new LinkedHashMap<>();

    public void addTransition(String fromStatus, String action, String toStatus, WorkflowRule... rules) {
        transitions.put(key(fromStatus, action),
                new Transition(fromStatus, action, toStatus, new ArrayList<>(Arrays.asList(rules))));
    }

    public List<Transition> getTransitions() { return new ArrayList<>(transitions.values()); }

    /** Acciones que se pueden aplicar desde un status (para mostrar botones). */
    public List<String> availableActions(String status) {
        List<String> actions = new ArrayList<>();
        for (Transition t : transitions.values()) {
            if (t.fromStatus.equals(status)) {
                actions.add(t.action);
            }
        }
        return actions;
    }

    /** Intenta aplicar la accion. Devuelve true si el trade cambio de status. */
    public boolean apply(Trade trade, String action, List<String> errors) {
        Transition t = transitions.get(key(trade.getStatus(), action));
        if (t == null) {
            errors.add("Accion " + action + " no permitida desde status " + trade.getStatus());
            return false;
        }

        // 1) Primero TODOS los check. Si alguno falla, no se toca nada.
        boolean allOk = true;
        for (WorkflowRule rule : t.rules) {
            if (!rule.check(trade, errors)) {
                allOk = false;
            }
        }
        if (!allOk) {
            AppLog.log("Workflow", "Trade " + label(trade) + " " + action + " RECHAZADO: " + String.join(" | ", errors));
            return false;
        }

        // 2) Despues los update, y finalmente el cambio de status.
        for (WorkflowRule rule : t.rules) {
            rule.update(trade);
        }
        AppLog.log("Workflow", "Trade " + label(trade) + ": " + trade.getStatus() + " --" + action + "--> " + t.toStatus);
        trade.setStatus(t.toStatus);
        return true;
    }

    private static String label(Trade trade) {
        return trade.getId() == 0 ? "(nuevo " + trade.getCounterparty() + ")" : String.valueOf(trade.getId());
    }

    private static String key(String status, String action) {
        return status + "|" + action;
    }
}
