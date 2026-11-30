package minicalypso.scheduling;

import minicalypso.bo.BOTransfer;
import minicalypso.service.DSConnection;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Netting de pagos: si con el mismo cliente, en la misma moneda y el mismo dia
 * hay varios transfers pendientes, se reemplazan por UNO solo por la diferencia.
 *
 * Ejemplo pyme: el exportador cobra USD 30.000 y paga USD 12.000 el mismo dia
 * -> se mueve un solo transfer de USD 18.000. Menos comisiones y menos riesgo.
 *
 * En Calypso real el netting se configura por contraparte (Netting Type en la SDI / LE attributes).
 */
public class NettingTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Agrupa transfers pendientes por cliente + moneda + fecha valor";
    }

    @Override
    public boolean process(LocalDate valDate) {
        DSConnection ds = DSConnection.getDefault();
        Map<String, List<BOTransfer>> groups = ds.getAllTransfers().stream()
                .filter(t -> BOTransfer.PENDING.equals(t.getStatus()))
                .filter(t -> !"NET".equals(t.getType()))
                .collect(Collectors.groupingBy(
                        t -> t.getCounterparty() + "|" + t.getCurrency() + "|" + t.getValueDate(),
                        LinkedHashMap::new,
                        Collectors.toList()));

        int netted = 0;
        for (List<BOTransfer> group : groups.values()) {
            if (group.size() < 2) {
                continue;
            }
            double net = group.stream().mapToDouble(BOTransfer::getSignedAmount).sum();
            BOTransfer first = group.get(0);
            BOTransfer netTransfer = new BOTransfer(0, first.getCounterparty(),
                    net >= 0 ? BOTransfer.RECEIVE : BOTransfer.PAY, "NET", first.getCurrency(),
                    Math.abs(net), first.getValueDate(), first.getMethod(), first.getAccount());
            ds.saveTransfer(netTransfer);
            for (BOTransfer t : group) {
                t.setStatus(BOTransfer.NETTED);
                t.setNettedIntoId(netTransfer.getId());
                ds.saveTransfer(t);
            }
            report(String.format("%d transfers de %s en %s del %s -> Transfer#%d neto %s %,.2f",
                    group.size(), first.getCounterparty(), first.getCurrency(), first.getValueDate(),
                    netTransfer.getId(), netTransfer.getDirection(), netTransfer.getAmount()));
            netted++;
        }
        if (netted == 0) {
            report("nada para netear");
        }
        return true;
    }
}
