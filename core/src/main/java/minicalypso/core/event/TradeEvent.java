package minicalypso.core.event;

import minicalypso.core.domain.Action;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;

/** Un trade cambio de estado por una accion de workflow. Lleva una copia del trade. */
public final class TradeEvent extends PSEvent {
    private final Trade trade;
    private final Action action;
    private final TradeStatus oldStatus;
    private final TradeStatus newStatus;

    public TradeEvent(Trade trade, Action action, TradeStatus oldStatus, TradeStatus newStatus) {
        this.trade = trade.copy();
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
    }

    public Trade getTrade() { return trade.copy(); }
    public Action getAction() { return action; }
    public TradeStatus getOldStatus() { return oldStatus; }
    public TradeStatus getNewStatus() { return newStatus; }

    @Override public String getEventType() { return "PSEventTrade"; }
    @Override public long getTradeId() { return trade.getId(); }

    @Override
    public String describe() {
        return "Trade " + trade.getId() + " " + action + ": " + oldStatus + " -> " + newStatus;
    }
}
