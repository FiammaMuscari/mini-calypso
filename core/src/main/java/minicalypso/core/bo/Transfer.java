package minicalypso.core.bo;

import minicalypso.core.domain.SettlementFlow.FlowDirection;
import minicalypso.core.domain.SettlementFlow.FlowType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Transferencia de back office: un movimiento de plata o de titulos con fecha valor. */
public class Transfer {

    public enum Status { PENDING, SETTLED, CANCELED }

    private long id;
    private final long tradeId;
    private final FlowType type;
    private final FlowDirection direction;
    private final String asset;
    private final BigDecimal amount;
    private final LocalDate valueDate;
    private Status status = Status.PENDING;

    public Transfer(long tradeId, FlowType type, FlowDirection direction, String asset, BigDecimal amount, LocalDate valueDate) {
        this.tradeId = tradeId;
        this.type = type;
        this.direction = direction;
        this.asset = asset;
        this.amount = amount;
        this.valueDate = valueDate;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getTradeId() { return tradeId; }
    public FlowType getType() { return type; }
    public FlowDirection getDirection() { return direction; }
    public String getAsset() { return asset; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getValueDate() { return valueDate; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public Transfer copy() {
        Transfer t = new Transfer(tradeId, type, direction, asset, amount, valueDate);
        t.id = id;
        t.status = status;
        return t;
    }

    @Override
    public String toString() {
        return String.format("Transfer %d [trade %d %s %s %s %s %s %s]", id, tradeId, type, direction,
                asset, amount.toPlainString(), valueDate, status);
    }
}
