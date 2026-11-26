package minicalypso.product;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * Plazo fijo: el cliente deposita hoy y al vencimiento recibe capital + interes.
 * Uso tipico en pymes: colocar el excedente de caja del mes.
 *
 * Para el banco es una DEUDA (le debe la plata al cliente), asi que no
 * genera riesgo de credito contra la pyme.
 *
 * En Calypso real se modela con productos tipo SimpleMM / CallNotice.
 */
public class TermDeposit extends Product {
    private final String currency;
    private final double principal;
    private final double annualRate;   // TNA, ej: 0.32 = 32%
    private final LocalDate startDate;
    private final LocalDate maturityDate;

    public TermDeposit(String currency, double principal, double annualRate,
                       LocalDate startDate, LocalDate maturityDate) {
        if (principal <= 0) {
            throw new IllegalArgumentException("El capital tiene que ser positivo");
        }
        if (!maturityDate.isAfter(startDate)) {
            throw new IllegalArgumentException("El vencimiento tiene que ser posterior al inicio");
        }
        this.currency = currency;
        this.principal = principal;
        this.annualRate = annualRate;
        this.startDate = startDate;
        this.maturityDate = maturityDate;
    }

    /** Interes total = capital x TNA x dias/365 */
    public double getInterest() {
        return principal * annualRate * yearFraction(startDate, maturityDate);
    }

    @Override
    public String getType() { return "TermDeposit"; }

    @Override
    public String getCurrency() { return currency; }

    @Override
    public double getNotional() { return principal; }

    @Override
    public LocalDate getStartDate() { return startDate; }

    @Override
    public LocalDate getMaturityDate() { return maturityDate; }

    @Override
    public boolean hasCreditRisk() { return false; }

    @Override
    public List<Cashflow> generateCashflows() {
        return Arrays.asList(
                new Cashflow(startDate, currency, principal, "PRINCIPAL"),
                new Cashflow(maturityDate, currency, -principal, "PRINCIPAL"),
                new Cashflow(maturityDate, currency, -getInterest(), "INTEREST"));
    }

    @Override
    public String describe() {
        long days = java.time.temporal.ChronoUnit.DAYS.between(startDate, maturityDate);
        return String.format("Plazo fijo %s %,.0f al %.2f%% TNA por %d dias (interes %s %,.2f), vence %s",
                currency, principal, annualRate * 100, days, currency, getInterest(), maturityDate);
    }

    public double getPrincipal() { return principal; }
    public double getAnnualRate() { return annualRate; }
}
