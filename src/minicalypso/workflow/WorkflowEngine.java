package minicalypso.workflow;

import minicalypso.core.Trade;

import java.util.ArrayList;
import java.util.HashMap;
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

    private static class Transition {
        final String toStatus;
        final List<WorkflowRule> rules;

        Transition(String toStatus, List<WorkflowRule> rules) {
            this.toStatus = toStatus;
            this.rules = rules;
        }
    }

    private final Map<String, Transition> transitions = new HashMap<>();

    public void addTransition(String fromStatus, String action, String toStatus, WorkflowRule... rules) {
        List<WorkflowRule> list = new ArrayList<>();
        for (WorkflowRule r : rules) {
            list.add(r);
        }
        transitions.put(key(fromStatus, action), new Transition(toStatus, list));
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
            return false;
        }

        // 2) Despues los update, y finalmente el cambio de status.
        for (WorkflowRule rule : t.rules) {
            rule.update(trade);
        }
        System.out.printf("  [Workflow] Trade %s: %s --%s--> %s%n",
                trade.getId() == 0 ? "(nuevo)" : String.valueOf(trade.getId()),
                trade.getStatus(), action, t.toStatus);
        trade.setStatus(t.toStatus);
        return true;
    }

    private static String key(String status, String action) {
        return status + "|" + action;
    }
}
