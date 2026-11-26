package minicalypso.pricer;

import minicalypso.product.FXForward;
import minicalypso.product.Loan;
import minicalypso.product.Product;
import minicalypso.product.TermDeposit;

/**
 * Elige el pricer para cada producto. En Calypso real esto se configura en
 * "Pricer Configuration" dentro del Pricing Environment.
 */
public final class Pricers {
    private Pricers() {}

    public static Pricer forProduct(Product product) {
        if (product instanceof FXForward) {
            return new PricerFXForward();
        }
        if (product instanceof TermDeposit) {
            return new PricerTermDeposit();
        }
        if (product instanceof Loan) {
            return new PricerLoan();
        }
        throw new IllegalArgumentException("No hay pricer para " + product.getType());
    }
}
