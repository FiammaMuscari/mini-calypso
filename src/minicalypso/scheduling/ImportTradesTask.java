package minicalypso.scheduling;

import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.service.DSConnection;
import minicalypso.sme.TradeFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;

/**
 * Carga masiva de trades desde un CSV (atributo FILE). Muy comun en proyectos
 * Calypso: integrar operaciones que vienen de otro sistema.
 *
 * Formato:  tipo,contraparte,moneda,monto,tasa,dias,opcion
 *   FX_SPOT / FX_FORWARD : tasa = tipo de cambio o MKT (mercado), opcion = BUY / SELL (lo que hace el cliente)
 *   TERM_DEPOSIT         : tasa = TNA (0.30 = 30%), dias = plazo
 *   LOAN                 : tasa = TNA, opcion = cantidad de cuotas
 *
 * Las lineas con error no frenan el proceso: se informan y se sigue (asi se
 * hace en produccion, nadie quiere que un archivo de 10.000 lineas falle por una).
 */
public class ImportTradesTask extends ScheduledTask {

    @Override
    public String getTaskInformation() {
        return "Importa trades desde un CSV";
    }

    @Override
    public boolean process(LocalDate valDate) {
        String file = getAttribute("FILE");
        List<String> lines;
        try {
            lines = Files.readAllLines(Paths.get(file), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            report("no se pudo leer " + file + ": " + e.getMessage());
            return false;
        }
        DSConnection ds = DSConnection.getDefault();
        int ok = 0;
        int failed = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            try {
                Trade trade = parse(line.split(",", -1));
                List<String> errors = ds.applyAction(trade, Status.NEW);
                if (errors.isEmpty()) {
                    ok++;
                    report("linea " + (i + 1) + ": Trade " + trade.getId() + " cargado (" + trade.getProduct().getType() + ")");
                } else {
                    failed++;
                    report("linea " + (i + 1) + ": " + errors);
                }
            } catch (RuntimeException e) {
                failed++;
                report("linea " + (i + 1) + " con error: " + e.getMessage());
            }
        }
        report(ok + " trades importados, " + failed + " lineas con error");
        return failed == 0;
    }

    private Trade parse(String[] c) {
        if (c.length < 7) {
            throw new IllegalArgumentException("se esperaban 7 columnas y hay " + c.length);
        }
        String type = c[0].trim();
        String cpty = c[1].trim();
        String ccy = c[2].trim();
        double amount = number(c[3], "monto");
        String rate = c[4].trim();
        int days = c[5].trim().isEmpty() ? 0 : (int) number(c[5], "dias");
        String option = c[6].trim();

        if (DSConnection.getDefault().getLegalEntity(cpty) == null) {
            throw new IllegalArgumentException("contraparte desconocida " + cpty);
        }

        Trade trade;
        switch (type) {
            case "FX_SPOT":
            case "FX_FORWARD":
                if (!"BUY".equals(option) && !"SELL".equals(option)) {
                    throw new IllegalArgumentException("opcion tiene que ser BUY o SELL");
                }
                int fxDays = "FX_SPOT".equals(type) ? 2 : days;
                Double fxRate = "MKT".equalsIgnoreCase(rate) ? null : number(rate, "tasa");
                trade = TradeFactory.fx(cpty, "BUY".equals(option), ccy, amount, fxDays, fxRate);
                break;
            case "TERM_DEPOSIT":
                trade = TradeFactory.termDeposit(cpty, ccy, amount, number(rate, "tasa"), days);
                break;
            case "LOAN":
                trade = TradeFactory.loan(cpty, ccy, amount, number(rate, "tasa"), (int) number(option, "cuotas"));
                break;
            default:
                throw new IllegalArgumentException("tipo desconocido " + type);
        }
        trade.addKeyword("Source", "CSV");
        return trade;
    }

    private static double number(String text, String field) {
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " invalido: '" + text.trim() + "'");
        }
    }
}
