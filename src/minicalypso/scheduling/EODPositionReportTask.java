package minicalypso.scheduling;

import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.service.DSConnection;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Reporte de fin de dia: nominal total por contraparte y moneda,
 * solo de trades VERIFIED del book indicado en el atributo "BOOK".
 *
 * Es el tipico ejercicio de entrevista "agrupa trades y suma con streams".
 * El SQL equivalente esta en el README.
 */
public class EODPositionReportTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Reporte EOD de posiciones por contraparte y moneda";
    }

    @Override
    public boolean process(LocalDate valDate) {
        String book = getAttribute("BOOK");
        List<Trade> trades = DSConnection.getDefault().getTrades();

        Map<String, Double> byCptyCcy = trades.stream()
                .filter(t -> Status.VERIFIED.equals(t.getStatus()))
                .filter(t -> book == null || book.equals(t.getBook()))
                .collect(Collectors.groupingBy(
                        t -> t.getCounterparty() + " / " + t.getCurrency(),
                        TreeMap::new,
                        Collectors.summingDouble(Trade::getSettlementAmount)));

        System.out.println("  " + getTaskInformation() + " - fecha " + valDate + " - book " + book);
        if (byCptyCcy.isEmpty()) {
            System.out.println("    (sin trades verificados)");
        }
        byCptyCcy.forEach((k, v) -> System.out.printf("    %-25s %,15.2f%n", k, v));
        return true;
    }
}
