package minicalypso.core.workflow;

import minicalypso.core.domain.Trade;

import java.util.List;

/**
 * Regla de workflow. Corre en cada transicion que la tenga configurada.
 *
 *  - check():  valida. Si devuelve false (y agrega un mensaje), la accion se rechaza.
 *              Corren todos los check, para informar todos los motivos juntos.
 *  - update(): modifica el trade. Solo corre si TODOS los check pasaron.
 *
 * Las implementaciones necesitan un constructor publico sin parametros:
 * las crea el ExtensionLoader por reflexion.
 */
public interface WorkflowRule {

    /**
     * @param trade    el trade como quedaria despues de la accion
     * @param oldTrade el trade guardado antes de la accion (null en NEW)
     * @param messages donde se agregan los motivos de rechazo
     */
    boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages);

    default void update(Trade trade, Trade oldTrade, RuleContext ctx) {
    }
}
