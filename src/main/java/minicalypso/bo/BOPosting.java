package minicalypso.bo;

import java.time.LocalDate;

/**
 * Asiento contable (debe / haber). En Calypso real: com.calypso.tk.bo.BOPosting
 * Lo genera el AccountingEngine segun "reglas contables" configuradas.
 *
 * Simplificacion: cuando se liquida un cobro, entra plata a la cuenta del banco
 * (NOSTRO) contra la cuenta del cliente; cuando se liquida un pago, al reves.
 */
public class BOPosting {
    private long id;
    private final long transferId;
    private final LocalDate date;
    private final String debitAccount;
    private final String creditAccount;
    private final String currency;
    private final double amount;
    private final String description;

    public BOPosting(long transferId, LocalDate date, String debitAccount, String creditAccount,
                     String currency, double amount, String description) {
        this.transferId = transferId;
        this.date = date;
        this.debitAccount = debitAccount;
        this.creditAccount = creditAccount;
        this.currency = currency;
        this.amount = amount;
        this.description = description;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getTransferId() { return transferId; }
    public LocalDate getDate() { return date; }
    public String getDebitAccount() { return debitAccount; }
    public String getCreditAccount() { return creditAccount; }
    public String getCurrency() { return currency; }
    public double getAmount() { return amount; }
    public String getDescription() { return description; }
}
