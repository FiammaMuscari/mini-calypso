package minicalypso.core.domain;

import minicalypso.core.domain.SettlementFlow.FlowDirection;
import minicalypso.core.domain.SettlementFlow.FlowType;

import java.math.BigDecimal;
import java.util.List;

/**
 * Compra o venta de moneda de contado. La cantidad esta en la moneda base
 * (USD) y el precio es el tipo de cambio en moneda cotizada (ARS por USD).
 */
public final class FXSpot extends Product {
    private final String baseCurrency;
    private final String quoteCurrency;

    public FXSpot(String baseCurrency, String quoteCurrency) {
        if (!baseCurrency.matches("[A-Z]{3}") || !quoteCurrency.matches("[A-Z]{3}") || baseCurrency.equals(quoteCurrency)) {
            throw new IllegalArgumentException("Par de monedas invalido");
        }
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
    }

    /** Arma el producto desde su clave, por ejemplo "USD/ARS". */
    public static FXSpot parse(String key) {
        String[] parts = key.split("/");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Par de monedas invalido");
        }
        return new FXSpot(parts[0], parts[1]);
    }

    @Override public String getType() { return "FXSpot"; }
    @Override public String getKey() { return baseCurrency + "/" + quoteCurrency; }
    @Override public String getCurrency() { return quoteCurrency; }

    public String getBaseCurrency() { return baseCurrency; }
    public String getQuoteCurrency() { return quoteCurrency; }

    @Override
    public BigDecimal cashAmount(BigDecimal quantity, BigDecimal rate) {
        return Money.round(quantity.multiply(rate));
    }

    /** Si el banco compra USD: recibe los dolares y paga los pesos. */
    @Override
    public List<SettlementFlow> settlementFlows(Trade trade) {
        boolean buy = trade.getDirection() == Direction.BUY;
        return List.of(
                new SettlementFlow(FlowType.CASH, buy ? FlowDirection.RECEIVE : FlowDirection.PAY, baseCurrency,
                        Money.round(trade.getQuantity())),
                new SettlementFlow(FlowType.CASH, buy ? FlowDirection.PAY : FlowDirection.RECEIVE, quoteCurrency,
                        trade.cashAmount()));
    }
}
