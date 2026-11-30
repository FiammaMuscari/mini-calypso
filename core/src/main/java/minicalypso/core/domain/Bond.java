package minicalypso.core.domain;

import minicalypso.core.domain.SettlementFlow.FlowDirection;
import minicalypso.core.domain.SettlementFlow.FlowType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Bono con cupon anual. La cantidad del trade es el valor nominal y el precio
 * es porcentaje (precio limpio): 100.000 nominales a 98,50 son 98.500.
 */
public final class Bond extends Product {
    private final String isin;
    private final String issuer;
    private final String currency;
    private final BigDecimal couponRate;
    private final LocalDate maturityDate;

    public Bond(String isin, String issuer, String currency, BigDecimal couponRate, LocalDate maturityDate) {
        this.isin = isin;
        this.issuer = issuer;
        this.currency = currency;
        this.couponRate = couponRate;
        this.maturityDate = maturityDate;
    }

    @Override public String getType() { return "Bond"; }
    @Override public String getKey() { return isin; }
    @Override public String getCurrency() { return currency; }

    public String getIsin() { return isin; }
    public String getIssuer() { return issuer; }
    public BigDecimal getCouponRate() { return couponRate; }
    public LocalDate getMaturityDate() { return maturityDate; }

    @Override
    public BigDecimal cashAmount(BigDecimal quantity, BigDecimal price) {
        return Money.round(quantity.multiply(price).movePointLeft(2));
    }

    /** El banco que compra recibe los titulos y paga la plata; el que vende, al reves. */
    @Override
    public List<SettlementFlow> settlementFlows(Trade trade) {
        boolean buy = trade.getDirection() == Direction.BUY;
        return List.of(
                new SettlementFlow(FlowType.SECURITY, buy ? FlowDirection.RECEIVE : FlowDirection.PAY, isin,
                        trade.getQuantity()),
                new SettlementFlow(FlowType.CASH, buy ? FlowDirection.PAY : FlowDirection.RECEIVE, currency,
                        trade.cashAmount()));
    }

    /** Ultima fecha de pago de cupon (anual, el mismo dia y mes del vencimiento). */
    public LocalDate lastCouponDate(LocalDate onDate) {
        LocalDate coupon = maturityDate;
        while (coupon.isAfter(onDate)) {
            coupon = coupon.minusYears(1);
        }
        return coupon;
    }
}
