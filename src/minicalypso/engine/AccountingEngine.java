package minicalypso.engine;

import minicalypso.bo.BOPosting;
import minicalypso.bo.BOTransfer;
import minicalypso.event.PSEvent;
import minicalypso.event.PSEventTransfer;
import minicalypso.service.DSConnection;

/**
 * Cuando un transfer se liquida, genera el asiento contable.
 *   Cobro (RECEIVE): Debe NOSTRO_<moneda>   / Haber CLIENTE_<contraparte>
 *   Pago  (PAY):     Debe CLIENTE_<contraparte> / Haber NOSTRO_<moneda>
 *
 * NOSTRO = la cuenta del banco donde realmente entra y sale la plata.
 * En Calypso real las reglas contables (Accounting Rules / Event Config) son
 * configurables y bastante mas ricas (devengamientos, revaluacion, etc.).
 */
public class AccountingEngine extends Engine {

    public AccountingEngine() {
        super("AccountingEngine");
    }

    @Override
    protected void onEvent(PSEvent event) {
        if (!(event instanceof PSEventTransfer)) {
            return;
        }
        BOTransfer t = ((PSEventTransfer) event).getTransfer();
        if (!BOTransfer.SETTLED.equals(t.getStatus())) {
            return;
        }
        String nostro = "NOSTRO_" + t.getCurrency();
        String client = "CLIENTE_" + t.getCounterparty();
        boolean receive = BOTransfer.RECEIVE.equals(t.getDirection());
        BOPosting p = new BOPosting(t.getId(), t.getValueDate(),
                receive ? nostro : client,
                receive ? client : nostro,
                t.getCurrency(), t.getAmount(),
                t.getType() + " " + t.getDirection() + " Transfer#" + t.getId());
        DSConnection.getDefault().savePosting(p);
        log(String.format("asiento Posting#%d: Debe %s / Haber %s %s %,.2f",
                p.getId(), p.getDebitAccount(), p.getCreditAccount(), p.getCurrency(), p.getAmount()));
    }
}
