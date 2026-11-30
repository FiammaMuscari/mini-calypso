package minicalypso.core.workflow;

import minicalypso.core.domain.Trade;

import java.util.List;

/** Resultado de aplicar una accion: si paso, como quedo el trade y los mensajes de las reglas. */
public record WorkflowResult(boolean accepted, Trade trade, List<String> messages) {

    static WorkflowResult accepted(Trade trade, List<String> messages) {
        return new WorkflowResult(true, trade, List.copyOf(messages));
    }

    static WorkflowResult rejected(Trade trade, List<String> messages) {
        return new WorkflowResult(false, trade, List.copyOf(messages));
    }
}
