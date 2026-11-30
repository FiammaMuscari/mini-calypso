package minicalypso.core.accounting.rules;

import minicalypso.core.accounting.AccountingContext;
import minicalypso.core.accounting.AccountingRule;
import minicalypso.core.bo.Posting;
import minicalypso.core.bo.Transfer;
import minicalypso.core.domain.SettlementFlow.FlowDirection;
import minicalypso.core.domain.SettlementFlow.FlowType;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.event.PSEvent;
import minicalypso.core.event.TradeEvent;
import minicalypso.core.event.TransferEvent;

import java.util.List;

/**
 * Regla contable base del producto (simplificada):
 *
 *  - Al verificar un trade, registra el compromiso por el efectivo:
 *      compra de bono: debe CARTERA_TITULOS / haber LIQUIDACIONES_PENDIENTES
 *    Las cuentas salen de accounting.Trade.TIPO.SENTIDO = DEBE/HABER.
 *
 *  - Al liquidarse una transferencia de plata, mueve el banco:
 *      pago:  debe LIQUIDACIONES_PENDIENTES / haber BANCO_MONEDA
 *      cobro: debe BANCO_MONEDA / haber LIQUIDACIONES_PENDIENTES
 */
public class TradeAccountingRule implements AccountingRule {

    @Override
    public List<Posting> generate(PSEvent event, AccountingContext ctx) {
        if (event instanceof TradeEvent te && te.getNewStatus() == TradeStatus.VERIFIED) {
            Trade t = te.getTrade();
            String key = t.getProduct().getType() + "." + t.getDirection();
            String[] acc = ctx.accounts(key, t.getDirection().name().equals("BUY")
                    ? "CARTERA/LIQUIDACIONES_PENDIENTES" : "LIQUIDACIONES_PENDIENTES/CARTERA");
            return List.of(new Posting(t.getId(), null, t.getTradeDate(), acc[0], acc[1], t.getCurrency(), t.cashAmount()));
        }
        if (event instanceof TransferEvent xe && xe.getNewStatus() == Transfer.Status.SETTLED) {
            Transfer x = xe.getTransfer();
            if (x.getType() != FlowType.CASH) {
                return List.of();
            }
            String bank = ctx.attribute("CASH_ACCOUNT", "BANCO") + "_" + x.getAsset();
            String pending = ctx.attribute("PENDING_ACCOUNT", "LIQUIDACIONES_PENDIENTES");
            boolean pay = x.getDirection() == FlowDirection.PAY;
            return List.of(new Posting(x.getTradeId(), x.getId(), x.getValueDate(), pay ? pending : bank,
                    pay ? bank : pending, x.getAsset(), x.getAmount()));
        }
        return List.of();
    }
}
