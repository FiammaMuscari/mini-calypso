package minicalypso.scheduling;

import minicalypso.bo.BOTransfer;
import minicalypso.service.DSConnection;

import java.time.LocalDate;

/**
 * Liquida los transfers pendientes cuya fecha valor ya llego.
 * Al pasar a SETTLED se publica el evento, y eso dispara el asiento contable
 * (AccountingEngine) y la orden de pago (MessageEngine).
 *
 * En Calypso real la liquidacion la confirman los mensajes que llegan del
 * agente/corresponsal (MT900/MT910, extractos MT950) y la conciliacion.
 */
public class SettlementTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Liquida transfers con fecha valor <= hoy";
    }

    @Override
    public boolean process(LocalDate valDate) {
        DSConnection ds = DSConnection.getDefault();
        int count = 0;
        for (BOTransfer t : ds.getAllTransfers()) {
            if (BOTransfer.PENDING.equals(t.getStatus()) && !t.getValueDate().isAfter(valDate)) {
                t.setStatus(BOTransfer.SETTLED);
                ds.saveTransfer(t);
                count++;
            }
        }
        report(count + " transfers liquidados al " + valDate);
        return true;
    }
}
