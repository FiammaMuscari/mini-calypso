package minicalypso.core.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Importes con 2 decimales y redondeo bancario. Nunca double para plata. */
public final class Money {
    private Money() {}

    public static BigDecimal round(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_EVEN);
    }

    public static BigDecimal of(String amount) {
        return round(new BigDecimal(amount));
    }
}
