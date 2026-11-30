package customx.accounting;

import minicalypso.core.accounting.AccountingContext;
import minicalypso.core.accounting.AccountingRule;
import minicalypso.core.bo.Posting;
import minicalypso.core.domain.Bond;
import minicalypso.core.domain.Direction;
import minicalypso.core.domain.Money;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.event.PSEvent;
import minicalypso.core.event.TradeEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Regla contable del banco: registra el interes corrido de un bono al
 * verificar la operacion. El core no lo hace; el banco lo agrega con esta
 * clase y activandola en accounting.rules.
 *
 *   interes corrido = nominal x cupon x dias desde el ultimo cupon / 365
 *
 * Cuentas: accounting.BondAccruedInterest.BUY / SELL = DEBE/HABER
 */
public class BondAccruedInterestAccountingRule implements AccountingRule {

    @Override
    public List<Posting> generate(PSEvent event, AccountingContext ctx) {
        if (!(event instanceof TradeEvent te) || te.getNewStatus() != TradeStatus.VERIFIED) {
            return List.of();
        }
        Trade t = te.getTrade();
        if (!(t.getProduct() instanceof Bond bond)) {
            return List.of();
        }
        BigDecimal accrued = accruedInterest(bond, t);
        if (accrued.signum() <= 0) {
            return List.of();
        }
        boolean buy = t.getDirection() == Direction.BUY;
        String[] acc = ctx.accounts(t.getDirection().name(), buy
                ? "INTERESES_CORRIDOS_A_COBRAR/LIQUIDACIONES_PENDIENTES"
                : "LIQUIDACIONES_PENDIENTES/INTERESES_CORRIDOS_A_PAGAR");
        return List.of(new Posting(t.getId(), null, t.getTradeDate(), acc[0], acc[1], t.getCurrency(), accrued));
    }

    static BigDecimal accruedInterest(Bond bond, Trade t) {
        long days = ChronoUnit.DAYS.between(bond.lastCouponDate(t.getSettleDate()), t.getSettleDate());
        return Money.round(t.getQuantity().multiply(bond.getCouponRate()).multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(365), 10, RoundingMode.HALF_EVEN));
    }
}
