package minicalypso.workflow.rule;

import minicalypso.core.Trade;
import minicalypso.refdata.LegalEntity;
import minicalypso.service.DSConnection;
import minicalypso.workflow.WorkflowRule;

import java.util.List;

/**
 * Regla que solo MODIFICA (su check siempre pasa): copia el segmento del cliente
 * y la fecha de verificacion a keywords del trade. Despues los reportes filtran por eso.
 */
public class SetSegmentTradeRule implements WorkflowRule {

    @Override
    public String getName() { return "SetSegment"; }

    @Override
    public boolean check(Trade trade, List<String> errors) {
        return true;
    }

    @Override
    public void update(Trade trade) {
        DSConnection ds = DSConnection.getDefault();
        LegalEntity le = ds.getLegalEntity(trade.getCounterparty());
        if (le != null) {
            trade.addKeyword("Segment", le.getSegment());
        }
        trade.addKeyword("VerifiedOn", ds.getValDate().toString());
    }
}
