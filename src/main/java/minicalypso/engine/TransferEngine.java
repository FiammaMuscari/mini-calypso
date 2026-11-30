package minicalypso.engine;

import minicalypso.bo.BOTransfer;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.event.PSEvent;
import minicalypso.event.PSEventTrade;
import minicalypso.product.Cashflow;
import minicalypso.refdata.SDI;
import minicalypso.service.DSConnection;

/**
 * Escucha trades:
 *  - VERIFIED: convierte cada cashflow del producto en un BOTransfer, usando
 *    la SDI de la contraparte en esa moneda (metodo y cuenta).
 *  - CANCELED: cancela los transfers que todavia no se liquidaron.
 */
public class TransferEngine extends Engine {

    public TransferEngine() {
        super("TransferEngine");
    }

    @Override
    protected void onEvent(PSEvent event) {
        if (!(event instanceof PSEventTrade)) {
            return;
        }
        Trade trade = ((PSEventTrade) event).getTrade();
        DSConnection ds = DSConnection.getDefault();

        if (Status.VERIFIED.equals(trade.getStatus()) && ds.getTransfers(trade.getId()).isEmpty()) {
            int count = 0;
            for (Cashflow cf : trade.getProduct().generateCashflows()) {
                SDI sdi = ds.findSDI(trade.getCounterparty(), cf.getCurrency()).orElse(null);
                String method = sdi == null ? "SIN_SDI" : sdi.getMethod();
                String account = sdi == null ? "-" : sdi.getAccount();
                String direction = cf.getAmount() >= 0 ? BOTransfer.RECEIVE : BOTransfer.PAY;
                ds.saveTransfer(new BOTransfer(trade.getId(), trade.getCounterparty(), direction, cf.getType(),
                        cf.getCurrency(), Math.abs(cf.getAmount()), cf.getDate(), method, account));
                count++;
            }
            log("trade " + trade.getId() + ": " + count + " transfers generados");
        } else if (Status.CANCELED.equals(trade.getStatus())) {
            for (BOTransfer t : ds.getTransfers(trade.getId())) {
                if (BOTransfer.PENDING.equals(t.getStatus())) {
                    t.setStatus(BOTransfer.CANCELED);
                    ds.saveTransfer(t);
                    log("cancelo Transfer#" + t.getId());
                }
            }
        }
    }
}
