package minicalypso.product;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

/**
 * Compra o venta de moneda a un tipo de cambio pactado HOY para una fecha futura.
 * Si la liquidacion es en 2 dias o menos se considera "spot" (contado).
 *
 * Uso tipico en pymes:
 *  - Importador: COMPRA dolares a futuro para pagarle a un proveedor -> se cubre de una suba del dolar.
 *  - Exportador: VENDE dolares a futuro que va a cobrar -> se cubre de una baja del dolar.
 *
 * En Calypso real: com.calypso.tk.product.FXForward / FX (spot).
 */
public class FXForward extends Product {
    private final String primaryCcy;     // ej: USD
    private final String quoteCcy;       // ej: ARS
    private final double amount;         // monto en primaryCcy
    private final double rate;           // quoteCcy por cada 1 primaryCcy (ej: 1085.50 ARS/USD)
    private final boolean clientBuysPrimary;
    private final LocalDate tradeDate;
    private final LocalDate settleDate;

    public FXForward(String primaryCcy, String quoteCcy, double amount, double rate,
                     boolean clientBuysPrimary, LocalDate tradeDate, LocalDate settleDate) {
        if (amount <= 0) {
            throw new IllegalArgumentException("El monto tiene que ser positivo");
        }
        if (rate <= 0) {
            throw new IllegalArgumentException("El tipo de cambio tiene que ser positivo");
        }
        this.primaryCcy = primaryCcy;
        this.quoteCcy = quoteCcy;
        this.amount = amount;
        this.rate = rate;
        this.clientBuysPrimary = clientBuysPrimary;
        this.tradeDate = tradeDate;
        this.settleDate = settleDate;
    }

    public boolean isSpot() {
        return ChronoUnit.DAYS.between(tradeDate, settleDate) <= 2;
    }

    @Override
    public String getType() { return isSpot() ? "FXSpot" : "FXForward"; }

    @Override
    public String getCurrency() { return primaryCcy; }

    @Override
    public double getNotional() { return amount; }

    @Override
    public LocalDate getStartDate() { return settleDate; }

    @Override
    public LocalDate getMaturityDate() { return settleDate; }

    /**
     * Si el cliente COMPRA dolares: el banco le paga USD y le cobra ARS.
     * Si el cliente VENDE dolares: el banco cobra USD y paga ARS.
     */
    @Override
    public List<Cashflow> generateCashflows() {
        double sign = clientBuysPrimary ? -1 : 1;
        return Arrays.asList(
                new Cashflow(settleDate, primaryCcy, sign * amount, "FX"),
                new Cashflow(settleDate, quoteCcy, -sign * amount * rate, "FX"));
    }

    @Override
    public String describe() {
        return String.format("Cliente %s %s %,.0f a %,.2f %s/%s, liquida %s",
                clientBuysPrimary ? "compra" : "vende", primaryCcy, amount, rate,
                quoteCcy, primaryCcy, settleDate);
    }

    public String getPrimaryCcy() { return primaryCcy; }
    public String getQuoteCcy() { return quoteCcy; }
    public double getAmount() { return amount; }
    public double getRate() { return rate; }
    public boolean isClientBuysPrimary() { return clientBuysPrimary; }
    public LocalDate getTradeDate() { return tradeDate; }
}
