package minicalypso.sme;

import minicalypso.core.Trade;
import minicalypso.product.FXForward;
import minicalypso.product.Loan;
import minicalypso.product.TermDeposit;
import minicalypso.service.DSConnection;

import java.time.LocalDate;

/**
 * Arma trades para el book de pymes. En Calypso real esto lo hace el usuario
 * en la Trade Window, o un proceso de carga (por ejemplo desde un home banking
 * o un archivo), y siempre se usa la fecha del sistema como trade date.
 */
public final class TradeFactory {
    public static final String BOOK = "PYMES_BA";

    /** Margen que cobra el banco sobre el tipo de cambio de mercado (0,3%). */
    public static final double FX_SPREAD = 0.003;

    private TradeFactory() {}

    public static double marketForward(String ccy, int days) {
        DSConnection ds = DSConnection.getDefault();
        LocalDate today = ds.getValDate();
        return ds.getPricingEnv().forward(ccy, "ARS", today, today.plusDays(days));
    }

    /**
     * Compra/venta de moneda contra pesos. Si rate es null se usa el forward de
     * mercado mas el margen del banco (el cliente siempre opera un poco peor que el mercado).
     */
    public static Trade fx(String counterparty, boolean clientBuys, String ccy, double amount, int days, Double rate) {
        DSConnection ds = DSConnection.getDefault();
        LocalDate today = ds.getValDate();
        double r;
        if (rate != null) {
            r = rate;
        } else {
            double market = marketForward(ccy, days);
            r = round2(clientBuys ? market * (1 + FX_SPREAD) : market * (1 - FX_SPREAD));
        }
        FXForward product = new FXForward(ccy, "ARS", amount, r, clientBuys, today, today.plusDays(days));
        return new Trade(product, counterparty, BOOK, today);
    }

    public static Trade termDeposit(String counterparty, String ccy, double principal, double annualRate, int days) {
        LocalDate today = DSConnection.getDefault().getValDate();
        return new Trade(new TermDeposit(ccy, principal, annualRate, today, today.plusDays(days)),
                counterparty, BOOK, today);
    }

    public static Trade loan(String counterparty, String ccy, double principal, double annualRate, int installments) {
        LocalDate today = DSConnection.getDefault().getValDate();
        return new Trade(new Loan(ccy, principal, annualRate, today, installments), counterparty, BOOK, today);
    }

    public static double round2(double x) {
        return Math.round(x * 100.0) / 100.0;
    }
}
