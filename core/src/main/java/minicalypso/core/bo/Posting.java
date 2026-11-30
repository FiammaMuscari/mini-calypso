package minicalypso.core.bo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Asiento contable de partida doble: una cuenta al debe y otra al haber por
 * el mismo importe y moneda. Los asientos no se borran: se revierten.
 */
public class Posting {
    private long id;
    private final long tradeId;
    private final Long transferId;
    private final LocalDate date;
    private final String debitAccount;
    private final String creditAccount;
    private final String currency;
    private final BigDecimal amount;
    private long eventId;
    private String eventType;
    private String ruleName;
    private Long reversalOf;

    public Posting(long tradeId, Long transferId, LocalDate date, String debitAccount, String creditAccount,
                   String currency, BigDecimal amount) {
        this.tradeId = tradeId;
        this.transferId = transferId;
        this.date = Objects.requireNonNull(date, "date");
        this.debitAccount = Objects.requireNonNull(debitAccount, "debitAccount");
        this.creditAccount = Objects.requireNonNull(creditAccount, "creditAccount");
        this.currency = Objects.requireNonNull(currency, "currency");
        this.amount = Objects.requireNonNull(amount, "amount");
    }

    /** Contraasiento: mismas cuentas al reves, para anular este asiento. */
    public Posting reversal(LocalDate onDate) {
        Posting r = new Posting(tradeId, transferId, onDate, creditAccount, debitAccount, currency, amount);
        r.reversalOf = id;
        r.ruleName = ruleName;
        return r;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getTradeId() { return tradeId; }
    public Long getTransferId() { return transferId; }
    public LocalDate getDate() { return date; }
    public String getDebitAccount() { return debitAccount; }
    public String getCreditAccount() { return creditAccount; }
    public String getCurrency() { return currency; }
    public BigDecimal getAmount() { return amount; }
    public long getEventId() { return eventId; }
    public void setEventId(long eventId) { this.eventId = eventId; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public Long getReversalOf() { return reversalOf; }
    public void setReversalOf(Long reversalOf) { this.reversalOf = reversalOf; }

    @Override
    public String toString() {
        return String.format("Posting %d [trade %d %s D:%s H:%s %s %s%s]", id, tradeId, date, debitAccount,
                creditAccount, currency, amount.toPlainString(), reversalOf == null ? "" : " reversa de " + reversalOf);
    }
}
