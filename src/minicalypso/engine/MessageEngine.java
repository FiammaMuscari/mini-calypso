package minicalypso.engine;

import minicalypso.bo.BOMessage;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.event.PSEventTrade;
import minicalypso.service.DSConnection;

/**
 * Cuando un trade queda VERIFIED, genera la confirmacion para la contraparte.
 * En Calypso real el texto sale de un template y el SenderEngine lo envia.
 */
public class MessageEngine extends Engine {

    public MessageEngine() {
        super("MessageEngine");
    }

    @Override
    protected void process(PSEventTrade event) {
        Trade trade = event.getTrade();
        if (!Status.VERIFIED.equals(trade.getStatus())) {
            return;
        }
        String body = String.format("Confirmamos %s %s %,.0f a %.2f, liquidacion %s",
                trade.getProduct(), trade.getCurrency(), trade.getQuantity(),
                trade.getPrice(), trade.getSettleDate());
        BOMessage msg = new BOMessage(trade.getId(), "CONFIRMATION", trade.getCounterparty(), body);
        DSConnection.getDefault().saveMessage(msg);
        log("genero " + msg);
    }
}
