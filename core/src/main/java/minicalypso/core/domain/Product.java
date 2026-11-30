package minicalypso.core.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lo especifico de lo que se opero. El Trade es el "sobre" comun
 * (contraparte, libro, fechas, estado); el Product sabe calcular importes
 * y que flujos de liquidacion genera.
 */
public abstract class Product {

    /** Tipo de producto, por ejemplo "Bond" o "FXSpot". */
    public abstract String getType();

    /** Identificador: ISIN de un bono o par de monedas de un FX. */
    public abstract String getKey();

    /** Moneda en la que se paga el trade. */
    public abstract String getCurrency();

    /** Importe en efectivo del trade para una cantidad y un precio. */
    public abstract BigDecimal cashAmount(BigDecimal quantity, BigDecimal price);

    /** Flujos que el trade genera al liquidar. */
    public abstract List<SettlementFlow> settlementFlows(Trade trade);
}
