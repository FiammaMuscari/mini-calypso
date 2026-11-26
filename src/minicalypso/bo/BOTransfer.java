package minicalypso.bo;

import java.time.LocalDate;

/**
 * Un movimiento de liquidacion: plata que el banco paga (PAY) o cobra (RECEIVE).
 * En Calypso real: com.calypso.tk.bo.BOTransfer
 *
 * Lo genera el TransferEngine a partir de los cashflows de un trade verificado.
 * Tiene su propio ciclo de vida:
 *   PENDING  -> SETTLED   (se liquido, lo hace el SettlementTask)
 *   PENDING  -> NETTED    (se agrupo con otros en un transfer neto)
 *   PENDING  -> CANCELED  (se cancelo el trade)
 */
public class BOTransfer {
    public static final String PENDING = "PENDING";
    public static final String SETTLED = "SETTLED";
    public static final String NETTED = "NETTED";
    public static final String CANCELED = "CANCELED";

    public static final String PAY = "PAY";
    public static final String RECEIVE = "RECEIVE";

    private long id;
    private final long tradeId;          // 0 si es un transfer neto
    private final String counterparty;
    private final String direction;      // PAY / RECEIVE
    private final String type;           // PRINCIPAL, INTEREST, FX, NET
    private final String currency;
    private final double amount;         // siempre positivo; el signo lo da direction
    private final LocalDate valueDate;
    private final String method;
    private final String account;
    private String status = PENDING;
    private long nettedIntoId;

    public BOTransfer(long tradeId, String counterparty, String direction, String type, String currency,
                      double amount, LocalDate valueDate, String method, String account) {
        this.tradeId = tradeId;
        this.counterparty = counterparty;
        this.direction = direction;
        this.type = type;
        this.currency = currency;
        this.amount = Math.round(amount * 100.0) / 100.0;
        this.valueDate = valueDate;
        this.method = method;
        this.account = account;
    }

    /** Positivo si el banco cobra, negativo si paga. */
    public double getSignedAmount() {
        return RECEIVE.equals(direction) ? amount : -amount;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getTradeId() { return tradeId; }
    public String getCounterparty() { return counterparty; }
    public String getDirection() { return direction; }
    public String getType() { return type; }
    public String getCurrency() { return currency; }
    public double getAmount() { return amount; }
    public LocalDate getValueDate() { return valueDate; }
    public String getMethod() { return method; }
    public String getAccount() { return account; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getNettedIntoId() { return nettedIntoId; }
    public void setNettedIntoId(long id) { this.nettedIntoId = id; }

    @Override
    public String toString() {
        return String.format("Transfer#%d [trade=%d %s %s %s %,.2f valor=%s via %s status=%s]",
                id, tradeId, direction, type, currency, amount, valueDate, method, status);
    }
}
