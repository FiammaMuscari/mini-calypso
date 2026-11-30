package minicalypso.core.workflow.rules;

import minicalypso.core.domain.Trade;
import minicalypso.core.workflow.RuleContext;
import minicalypso.core.workflow.WorkflowRule;

import java.time.DayOfWeek;
import java.util.List;

/** La fecha de liquidacion no puede ser anterior a la del trade ni caer en fin de semana. */
public class CheckSettleDateRule implements WorkflowRule {

    @Override
    public boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages) {
        if (trade.getTradeDate() == null || trade.getSettleDate() == null) {
            messages.add("CheckSettleDate: faltan fechas");
            return false;
        }
        if (trade.getSettleDate().isBefore(trade.getTradeDate())) {
            messages.add("CheckSettleDate: la liquidacion es anterior a la fecha del trade");
            return false;
        }
        DayOfWeek day = trade.getSettleDate().getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            messages.add("CheckSettleDate: la liquidacion cae " + (day == DayOfWeek.SATURDAY ? "sabado" : "domingo"));
            return false;
        }
        return true;
    }
}
