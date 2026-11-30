package minicalypso.core;

import minicalypso.core.domain.Bond;
import minicalypso.core.domain.FXSpot;
import minicalypso.core.domain.Trade;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceTest {
    private Platform p;

    @BeforeEach
    void start() {
        p = Platform.start();
    }

    @AfterEach
    void stop() {
        p.close();
    }

    @Test
    void tradesAreSavedAndReadBackWithTheirProduct() {
        long bondId = p.enter(TestTrades.bondBuy(p)).trade().getId();
        long fxId = p.enter(TestTrades.fxBuy("2500.50", "1050.25")).trade().getId();

        Trade bond = p.find(bondId);
        Bond product = assertInstanceOf(Bond.class, bond.getProduct());
        assertEquals(0, new BigDecimal("0.05").compareTo(product.getCouponRate()));
        assertEquals(TestTrades.SETTLE_DATE, bond.getSettleDate());

        Trade fx = p.find(fxId);
        assertInstanceOf(FXSpot.class, fx.getProduct());
        assertEquals("USD/ARS", fx.getProduct().getKey());
        // 2.500,50 x 1.050,25 = 2.626.150,125 -> redondeo bancario a 2.626.150,12
        assertEquals(0, new BigDecimal("2626150.12").compareTo(fx.cashAmount()));
        assertTrue(fxId > bondId);
    }

    @Test
    void referenceData() {
        assertEquals(2, p.services().reference().legalEntities().size());
        assertTrue(p.services().reference().findBond("NO_EXISTE").isEmpty());
    }

    @Test
    void invalidCurrencyPairIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> FXSpot.parse("USD/USD"));
        assertThrows(IllegalArgumentException.class, () -> FXSpot.parse("DROP TABLE"));
    }
}
