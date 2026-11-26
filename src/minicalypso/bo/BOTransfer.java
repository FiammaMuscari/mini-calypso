package minicalypso.bo;

import java.time.LocalDate;

/**
 * Un movimiento de liquidacion (plata o titulos que se mueven).
 * En Calypso real: com.calypso.tk.bo.BOTransfer
 *
 * Lo genera el TransferEngine a partir de un trade verificado.
 * Tambien tiene su propio workflow (PENDING -> SETTLED, etc.).
 */
public class BOTransfer {
    private static long nextId = 1;

    private final long id;
    private final long tradeId;
    private final String currency;
    private final double amount;
    private final LocalDate valueDate;
    private final String method;
    private final String account;
    private String status = "PENDING";

    public BOTransfer(long tradeId, String currency, double amount, LocalDate valueDate,
                      String method, String account) {
        this.id = nextId++;
        this.tradeId = tradeId;
        this.currency = currency;
        this.amount = amount;
        this.valueDate = valueDate;
        this.method = method;
        this.account = account;
    }

    public long getId() { return id; }
    public long getTradeId() { return tradeId; }
    public String getCurrency() { return currency; }
    public double getAmount() { return amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return String.format("Transfer#%d [trade=%d %s %,.2f valor=%s via %s cta=%s status=%s]",
                id, tradeId, currency, amount, valueDate, method, account, status);
    }
}
