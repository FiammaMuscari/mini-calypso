package minicalypso.core.accounting;

import minicalypso.core.bo.Posting;
import minicalypso.core.event.PSEvent;

import java.util.List;

/**
 * Regla contable: dado un evento, devuelve los asientos que corresponden
 * (o ninguno, si el evento no le interesa). Las reglas activas y sus cuentas
 * se configuran en domain values (accounting.rules y accounting.NOMBRE.*).
 */
public interface AccountingRule {

    List<Posting> generate(PSEvent event, AccountingContext ctx);
}
