package minicalypso.engine;

import minicalypso.bo.BOTransfer;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.event.PSEventTrade;
import minicalypso.refdata.SDI;
import minicalypso.service.DSConnection;

/**
 * Cuando un trade queda VERIFIED, genera el BOTransfer (el pago a liquidar)
 * usando la SDI de la contraparte.
 * Si el trade se cancela, cancela sus transfers.
 */
public class TransferEngine extends Engine {

    public TransferEngine() {
        super("TransferEngine");
    }

    @Override
    protected void process(PSEventTrade event) {
        Trade trade = event.getTrade();
        DSConnection ds = DSConnection.getDefault();

        if (Status.VERIFIED.equals(trade.getStatus())) {
            SDI sdi = ds.findSDI(trade.getCounterparty(), trade.getCurrency()).orElseThrow(
                    () -> new IllegalStateException("Sin SDI: la regla CheckSDI deberia haberlo frenado"));
            BOTransfer transfer = new BOTransfer(trade.getId(), trade.getCurrency(),
                    trade.getSettlementAmount(), trade.getSettleDate(), sdi.getMethod(), sdi.getAccount());
            ds.saveTransfer(transfer);
            log("genero " + transfer);
        } else if (Status.CANCELED.equals(trade.getStatus())) {
            for (BOTransfer t : ds.getTransfers(trade.getId())) {
                t.setStatus("CANCELED");
                log("cancelo Transfer#" + t.getId());
            }
        }
    }
}
