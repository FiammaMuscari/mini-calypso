package minicalypso.core.workflow;

import minicalypso.core.domain.Action;
import minicalypso.core.domain.TradeStatus;

import java.util.List;

/** ESTADO + ACCION = ESTADO NUEVO, con las reglas que corren en el medio. */
public record WorkflowTransition(TradeStatus from, Action action, TradeStatus to, List<String> rules) {

    /** Lee una transicion escrita como "PENDING:VERIFY:VERIFIED". */
    public static WorkflowTransition parse(String text, List<String> rules) {
        String[] parts = text.trim().split(":");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Transicion mal escrita: " + text + " (se espera DESDE:ACCION:HASTA)");
        }
        return new WorkflowTransition(TradeStatus.valueOf(parts[0].trim()), Action.valueOf(parts[1].trim()),
                TradeStatus.valueOf(parts[2].trim()), List.copyOf(rules));
    }
}
