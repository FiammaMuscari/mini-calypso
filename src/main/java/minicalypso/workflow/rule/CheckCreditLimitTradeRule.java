package minicalypso.workflow.rule;

import minicalypso.core.Trade;
import minicalypso.refdata.LegalEntity;
import minicalypso.service.DSConnection;
import minicalypso.workflow.WorkflowRule;

import java.util.List;

/**
 * "No dejar que una pyme supere su limite de credito".
 * Exposicion actual + nominal de este trade (en USD) <= limite de la LegalEntity.
 * Los plazos fijos no cuentan: ahi el que debe es el banco.
 *
 * En Calypso real esto lo resuelve el modulo de limites (Credit Risk / CRE),
 * que se consulta desde una regla de workflow muy parecida a esta.
 */
public class CheckCreditLimitTradeRule implements WorkflowRule {

    @Override
    public String getName() { return "CheckCreditLimit"; }

    @Override
    public boolean check(Trade trade, List<String> errors) {
        DSConnection ds = DSConnection.getDefault();
        LegalEntity le = ds.getLegalEntity(trade.getCounterparty());
        if (le == null) {
            errors.add("CheckCreditLimit: no existe la LegalEntity " + trade.getCounterparty());
            return false;
        }
        if (!trade.getProduct().hasCreditRisk()) {
            return true;
        }
        double current = ds.exposureUsd(trade.getCounterparty());
        double added = ds.getPricingEnv().toUsd(trade.getNotional(), trade.getCurrency());
        if (current + added > le.getCreditLimitUsd()) {
            errors.add(String.format(
                    "CheckCreditLimit: exposicion USD %,.0f + %,.0f = %,.0f supera el limite de USD %,.0f",
                    current, added, current + added, le.getCreditLimitUsd()));
            return false;
        }
        return true;
    }

    @Override
    public void update(Trade trade) {
        // Solo valida.
    }
}
