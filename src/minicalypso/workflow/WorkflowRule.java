package minicalypso.workflow;

import minicalypso.core.Trade;

import java.util.List;

/**
 * Regla de workflow. En Calypso real: com.calypso.tk.bo.workflow.WfTradeRule
 *
 * ESTO ES LO QUE MAS VAS A PROGRAMAR en un proyecto Calypso.
 * Cada transicion del workflow (status + accion) puede tener reglas:
 *
 *   check()  -> valida. Si devuelve false, la accion se rechaza
 *               y el usuario ve los mensajes de "errors".
 *   update() -> modifica el trade (poner keywords, calcular campos...)
 *               solo se ejecuta si todos los check() dieron true.
 *
 * En Calypso real la clase se llama <Nombre>TradeRule y se pone en el paquete
 * calypsox.tk.bo.workflow.rule para que el sistema la encuentre por nombre.
 */
public interface WorkflowRule {
    String getName();

    boolean check(Trade trade, List<String> errors);

    void update(Trade trade);
}
