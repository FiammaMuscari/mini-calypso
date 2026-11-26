package minicalypso.engine;

import minicalypso.bo.BOMessage;
import minicalypso.bo.BOTransfer;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.event.PSEvent;
import minicalypso.event.PSEventTrade;
import minicalypso.event.PSEventTransfer;
import minicalypso.service.DSConnection;

/**
 * Genera los mensajes de back office:
 *  - Trade VERIFIED  -> CONFIRMATION al cliente (queda PENDING hasta que el cliente confirma)
 *  - Trade CONFIRMED -> la confirmacion pasa a ACK (el cliente la firmo)
 *  - Trade CANCELED  -> CANCELLATION
 *  - Transfer de pago SETTLED -> orden de pago: MT103 por SWIFT si es moneda extranjera,
 *                                TRANSFERENCIA_LOCAL si es en pesos
 */
public class MessageEngine extends Engine {

    public MessageEngine() {
        super("MessageEngine");
    }

    @Override
    protected void onEvent(PSEvent event) {
        DSConnection ds = DSConnection.getDefault();
        if (event instanceof PSEventTrade) {
            PSEventTrade e = (PSEventTrade) event;
            Trade trade = e.getTrade();
            if (Status.VERIFIED.equals(trade.getStatus()) && Status.VERIFY.equals(e.getAction())) {
                save(ds, new BOMessage(trade.getId(), 0, "CONFIRMATION", trade.getCounterparty(),
                        "Confirmamos: " + trade.getProduct().describe(), "PENDING"));
            } else if (Status.CONFIRMED.equals(trade.getStatus())) {
                for (BOMessage m : ds.getAllMessages()) {
                    if (m.getTradeId() == trade.getId() && "CONFIRMATION".equals(m.getType())) {
                        m.setStatus("ACK");
                        log("Message#" + m.getId() + " confirmado por el cliente (ACK)");
                    }
                }
            } else if (Status.CANCELED.equals(trade.getStatus())) {
                save(ds, new BOMessage(trade.getId(), 0, "CANCELLATION", trade.getCounterparty(),
                        "Anulamos la operacion " + trade.getId(), "SENT"));
            }
        } else if (event instanceof PSEventTransfer) {
            BOTransfer t = ((PSEventTransfer) event).getTransfer();
            if (BOTransfer.SETTLED.equals(t.getStatus()) && BOTransfer.PAY.equals(t.getDirection())) {
                String type = "ARS".equals(t.getCurrency()) ? "TRANSFERENCIA_LOCAL" : "MT103";
                save(ds, new BOMessage(t.getTradeId(), t.getId(), type, t.getCounterparty(),
                        String.format("Pago %s %,.2f a %s cuenta %s (Transfer#%d)",
                                t.getCurrency(), t.getAmount(), t.getCounterparty(), t.getAccount(), t.getId()),
                        "SENT"));
            }
        }
    }

    private void save(DSConnection ds, BOMessage m) {
        ds.saveMessage(m);
        log("genero Message#" + m.getId() + " " + m.getType() + " para " + m.getReceiver());
    }
}
