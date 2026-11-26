package minicalypso.product;

import java.time.LocalDate;

/**
 * Un flujo de fondos futuro de un producto, visto desde el BANCO:
 *   monto positivo = el banco cobra, monto negativo = el banco paga.
 *
 * En Calypso real cada producto genera sus cashflows (CashFlowSet) y el
 * TransferEngine los convierte en BOTransfers.
 */
public class Cashflow {
    private final LocalDate date;
    private final String currency;
    private final double amount;
    private final String type;   // PRINCIPAL, INTEREST, FX

    public Cashflow(LocalDate date, String currency, double amount, String type) {
        this.date = date;
        this.currency = currency;
        this.amount = Math.round(amount * 100.0) / 100.0;
        this.type = type;
    }

    public LocalDate getDate() { return date; }
    public String getCurrency() { return currency; }
    public double getAmount() { return amount; }
    public String getType() { return type; }

    @Override
    public String toString() {
        return String.format("%s %s %,.2f %s", date, currency, amount, type);
    }
}
