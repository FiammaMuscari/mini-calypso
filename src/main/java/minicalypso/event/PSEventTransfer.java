package minicalypso.event;

import minicalypso.bo.BOTransfer;

/**
 * Se publica cada vez que se crea o cambia un transfer.
 * En Calypso real: com.calypso.tk.event.PSEventTransfer
 */
public class PSEventTransfer extends PSEvent {
    private final BOTransfer transfer;

    public PSEventTransfer(BOTransfer transfer) {
        this.transfer = transfer;
    }

    public BOTransfer getTransfer() { return transfer; }

    @Override
    public String describe() {
        return "PSEventTransfer transfer=" + transfer.getId() + " status=" + transfer.getStatus();
    }
}
