package minicalypso.event;

import minicalypso.core.Trade;

/**
 * Evento que se publica cada vez que se guarda un trade.
 * En Calypso real: com.calypso.tk.event.PSEventTrade (PS = Publish/Subscribe)
 *
 * Calypso es "orientado a eventos": guardar algo dispara un evento,
 * y los engines que estan suscriptos reaccionan.
 */
public class PSEventTrade {
    private final Trade trade;

    public PSEventTrade(Trade trade) {
        this.trade = trade;
    }

    public Trade getTrade() { return trade; }
}
