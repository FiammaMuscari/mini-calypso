package minicalypso.core;

import minicalypso.core.domain.Bond;
import minicalypso.core.domain.Direction;
import minicalypso.core.domain.FXSpot;
import minicalypso.core.domain.Trade;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Trades de ejemplo para los tests. Lunes 30/11/2026, liquidacion miercoles 02/12/2026. */
public final class TestTrades {
    public static final LocalDate TRADE_DATE = LocalDate.of(2026, 11, 30);
    public static final LocalDate SETTLE_DATE = LocalDate.of(2026, 12, 2);
    public static final String ISIN = "AR0000000001";

    private TestTrades() {}

    public static Trade bondBuy(Platform p) {
        Bond bond = p.services().reference().findBond(ISIN).orElseThrow();
        return new Trade(bond, "BANCO_CORRESPONSAL", "TESORERIA", Direction.BUY,
                new BigDecimal("100000"), new BigDecimal("98.50"), TRADE_DATE, SETTLE_DATE);
    }

    public static Trade fxBuy(String usd, String rate) {
        return new Trade(new FXSpot("USD", "ARS"), "IMPORTADORA_DEL_SUR", "PYMES", Direction.BUY,
                new BigDecimal(usd), new BigDecimal(rate), TRADE_DATE, SETTLE_DATE);
    }
}
