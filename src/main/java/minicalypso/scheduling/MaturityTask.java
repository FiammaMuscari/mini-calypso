package minicalypso.scheduling;

import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.service.DSConnection;

import java.time.LocalDate;
import java.util.List;

/**
 * Aplica la accion MATURE a los trades que ya vencieron. Al quedar MATURED
 * dejan de contar contra el limite de credito del cliente.
 */
public class MaturityTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Pasa a MATURED los trades vencidos";
    }

    @Override
    public boolean process(LocalDate valDate) {
        DSConnection ds = DSConnection.getDefault();
        int count = 0;
        for (Trade trade : ds.getTrades()) {
            if (Status.isLive(trade.getStatus()) && !trade.getProduct().getMaturityDate().isAfter(valDate)) {
                List<String> errors = ds.applyAction(trade, Status.MATURE);
                if (errors.isEmpty()) {
                    count++;
                } else {
                    report("no se pudo vencer el trade " + trade.getId() + ": " + errors);
                }
            }
        }
        report(count + " trades vencidos al " + valDate);
        return true;
    }
}
