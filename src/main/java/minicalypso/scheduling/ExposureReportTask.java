package minicalypso.scheduling;

import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.refdata.LegalEntity;
import minicalypso.service.DSConnection;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Reporte de riesgo por cliente: limite, exposicion, % de uso y nominal por producto.
 * Es el tipico ejercicio de entrevista "agrupa trades y suma con streams".
 * El SQL equivalente esta en el README.
 */
public class ExposureReportTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Exposicion de credito por cliente";
    }

    @Override
    public boolean process(LocalDate valDate) {
        DSConnection ds = DSConnection.getDefault();
        report("Exposicion al " + valDate);
        for (LegalEntity le : ds.getLegalEntities()) {
            double exposure = ds.exposureUsd(le.getCode());
            Map<String, Double> byProduct = ds.getTrades().stream()
                    .filter(t -> t.getCounterparty().equals(le.getCode()))
                    .filter(t -> Status.isLive(t.getStatus()))
                    .collect(Collectors.groupingBy(
                            (Trade t) -> t.getProduct().getType(),
                            TreeMap::new,
                            Collectors.summingDouble(t -> ds.getPricingEnv().toUsd(t.getNotional(), t.getCurrency()))));
            report(String.format("  %-22s limite USD %,10.0f  uso USD %,10.0f (%5.1f%%)  %s",
                    le.getCode(), le.getCreditLimitUsd(), exposure,
                    100 * exposure / le.getCreditLimitUsd(), byProduct));
        }
        return true;
    }
}
