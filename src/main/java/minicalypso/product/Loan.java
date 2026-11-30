package minicalypso.product;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Prestamo con cuotas mensuales, sistema aleman: el capital se devuelve en
 * partes iguales y el interes se calcula sobre el saldo que queda.
 * Uso tipico en pymes: capital de trabajo, compra de una maquina.
 *
 * En Calypso real: com.calypso.tk.product.Loan (o productos de credito custom).
 */
public class Loan extends Product {
    private final String currency;
    private final double principal;
    private final double annualRate;
    private final LocalDate startDate;
    private final int installments;

    public Loan(String currency, double principal, double annualRate, LocalDate startDate, int installments) {
        if (principal <= 0) {
            throw new IllegalArgumentException("El capital tiene que ser positivo");
        }
        if (installments < 1) {
            throw new IllegalArgumentException("Tiene que tener al menos una cuota");
        }
        this.currency = currency;
        this.principal = principal;
        this.annualRate = annualRate;
        this.startDate = startDate;
        this.installments = installments;
    }

    public LocalDate installmentDate(int i) {
        return startDate.plusMonths(i);
    }

    /** Capital que todavia debe el cliente a una fecha. */
    public double getOutstanding(LocalDate date) {
        double amortization = principal / installments;
        int paid = 0;
        for (int i = 1; i <= installments; i++) {
            if (!installmentDate(i).isAfter(date)) {
                paid++;
            }
        }
        return principal - amortization * paid;
    }

    /** Interes devengado desde la ultima cuota (o desde el inicio) hasta la fecha. */
    public double getAccruedInterest(LocalDate date) {
        if (date.isBefore(startDate) || !date.isBefore(getMaturityDate())) {
            return 0;
        }
        LocalDate last = startDate;
        for (int i = 1; i <= installments; i++) {
            if (!installmentDate(i).isAfter(date)) {
                last = installmentDate(i);
            }
        }
        return getOutstanding(date) * annualRate * yearFraction(last, date);
    }

    @Override
    public String getType() { return "Loan"; }

    @Override
    public String getCurrency() { return currency; }

    @Override
    public double getNotional() { return principal; }

    @Override
    public LocalDate getStartDate() { return startDate; }

    @Override
    public LocalDate getMaturityDate() { return installmentDate(installments); }

    /** Desembolso (el banco paga) y despues capital + interes de cada cuota (el banco cobra). */
    @Override
    public List<Cashflow> generateCashflows() {
        List<Cashflow> flows = new ArrayList<>();
        flows.add(new Cashflow(startDate, currency, -principal, "PRINCIPAL"));
        double amortization = principal / installments;
        double outstanding = principal;
        LocalDate previous = startDate;
        for (int i = 1; i <= installments; i++) {
            LocalDate date = installmentDate(i);
            double interest = outstanding * annualRate * yearFraction(previous, date);
            flows.add(new Cashflow(date, currency, amortization, "PRINCIPAL"));
            flows.add(new Cashflow(date, currency, interest, "INTEREST"));
            outstanding -= amortization;
            previous = date;
        }
        return flows;
    }

    @Override
    public String describe() {
        return String.format("Prestamo %s %,.0f al %.2f%% TNA en %d cuotas mensuales (sistema aleman), vence %s",
                currency, principal, annualRate * 100, installments, getMaturityDate());
    }

    public double getPrincipal() { return principal; }
    public double getAnnualRate() { return annualRate; }
    public int getInstallments() { return installments; }
}
