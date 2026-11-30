package minicalypso.core.engine;

import minicalypso.core.Services;
import minicalypso.core.bo.Transfer;
import minicalypso.core.domain.SettlementFlow;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.event.TradeEvent;
import minicalypso.core.event.TransferEvent;

/**
 * Genera las transferencias de plata y de titulos cuando un trade se verifica,
 * y las cancela si el trade sale de VERIFIED (se corrige o se cancela).
 */
public class TransferEngine implements Engine {
    private Services services;

    @Override
    public String getName() {
        return "TransferEngine";
    }

    @Override
    public void start(Services services) {
        this.services = services;
        services.eventBus().subscribe(TradeEvent.class, getName(), this::onTrade);
    }

    void onTrade(TradeEvent e) {
        if (e.getNewStatus() == TradeStatus.VERIFIED) {
            Trade trade = e.getTrade();
            for (SettlementFlow f : trade.getProduct().settlementFlows(trade)) {
                Transfer t = new Transfer(trade.getId(), f.type(), f.direction(), f.asset(), f.amount(), trade.getSettleDate());
                services.transfers().save(t);
                services.eventBus().publish(new TransferEvent(t, null, Transfer.Status.PENDING));
            }
        } else if (e.getOldStatus() == TradeStatus.VERIFIED) {
            for (Transfer t : services.transfers().findByTrade(e.getTradeId())) {
                if (t.getStatus() == Transfer.Status.PENDING) {
                    t.setStatus(Transfer.Status.CANCELED);
                    services.transfers().save(t);
                    services.eventBus().publish(new TransferEvent(t, Transfer.Status.PENDING, Transfer.Status.CANCELED));
                }
            }
        }
    }
}
