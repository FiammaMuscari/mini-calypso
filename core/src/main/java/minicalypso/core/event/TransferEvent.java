package minicalypso.core.event;

import minicalypso.core.bo.Transfer;

/** Una transferencia cambio de estado (por ejemplo, se liquido en el cierre). */
public final class TransferEvent extends PSEvent {
    private final Transfer transfer;
    private final Transfer.Status oldStatus;
    private final Transfer.Status newStatus;

    public TransferEvent(Transfer transfer, Transfer.Status oldStatus, Transfer.Status newStatus) {
        this.transfer = transfer.copy();
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
    }

    public Transfer getTransfer() { return transfer.copy(); }
    public Transfer.Status getOldStatus() { return oldStatus; }
    public Transfer.Status getNewStatus() { return newStatus; }

    @Override public String getEventType() { return "PSEventTransfer"; }
    @Override public long getTradeId() { return transfer.getTradeId(); }

    @Override
    public String describe() {
        return "Transfer " + transfer.getId() + " " + oldStatus + " -> " + newStatus;
    }
}
