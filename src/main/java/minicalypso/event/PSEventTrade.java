package minicalypso.event;

import minicalypso.core.Trade;

/**
 * Se publica cada vez que se guarda un trade (despues de pasar el workflow).
 * En Calypso real: com.calypso.tk.event.PSEventTrade
 */
public class PSEventTrade extends PSEvent {
    private final Trade trade;
    private final String action;

    public PSEventTrade(Trade trade, String action) {
        this.trade = trade;
        this.action = action;
    }

    public Trade getTrade() { return trade; }
    public String getAction() { return action; }

    @Override
    public String describe() {
        return "PSEventTrade trade=" + trade.getId() + " action=" + action + " status=" + trade.getStatus();
    }
}
