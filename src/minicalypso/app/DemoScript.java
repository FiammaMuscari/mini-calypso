package minicalypso.app;

import minicalypso.core.AppLog;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.service.DSConnection;
import minicalypso.sme.SmeScenarios;

/**
 * Recorrido completo de un mes en la vida del book de pymes:
 *  1. Se cargan los 8 escenarios (algunos rechazados a proposito)
 *  2. Se resuelven los rechazos: aprobacion de supervisor, alta de SDI, cancelacion
 *  3. Los clientes firman las confirmaciones
 *  4. Se importa un CSV con mas operaciones
 *  5. Valuacion, shock de devaluacion y reporte de exposicion
 *  6. 35 cierres diarios: netting, liquidaciones, asientos, vencimientos
 */
public final class DemoScript {

    private DemoScript() {}

    public static void runFull() {
        DSConnection ds = Bootstrap.setup();

        step("1. Escenarios pyme");
        for (SmeScenarios.Scenario s : SmeScenarios.all()) {
            AppLog.log("Escenario", s.title + ": " + s.need);
            for (String line : SmeScenarios.run(s.id)) {
                AppLog.log("Escenario", "  " + line);
            }
        }

        step("2. Resolver los rechazos");
        Trade export = findPending(ds, "EXPORTADORA_PATAGONIA");
        if (export != null) {
            AppLog.log("Demo", Operations.approve(export.getId(), "supervisora.mesa"));
            AppLog.log("Demo", Operations.applyAction(export.getId(), Status.VERIFY));
        }
        Trade cafe = findPending(ds, "CAFE_EL_PUERTO");
        if (cafe != null) {
            AppLog.log("Demo", Operations.addSdi("CAFE_EL_PUERTO", "USD"));
            AppLog.log("Demo", Operations.applyAction(cafe.getId(), Status.VERIFY));
        }
        Trade secondLoan = findPending(ds, "TALLER_METALURGICO");
        if (secondLoan != null) {
            AppLog.log("Demo", "El comite de credito no amplia el limite: se cancela el segundo prestamo");
            AppLog.log("Demo", Operations.applyAction(secondLoan.getId(), Status.CANCEL));
        }

        step("3. Los clientes firman las confirmaciones");
        AppLog.log("Demo", Operations.confirmAll());

        step("4. Importacion de CSV");
        AppLog.log("Demo", Operations.runTask("IMPORT"));
        AppLog.log("Demo", Operations.verifyAllPending());

        step("5. Valuacion, shock y riesgo");
        AppLog.log("Demo", Operations.runTask("MTM"));
        AppLog.log("Demo", Operations.shockArs(10));
        AppLog.log("Demo", Operations.runTask("EXPOSURE"));

        step("6. Un mes de cierres diarios");
        AppLog.log("Demo", Operations.endOfDay(35));
        AppLog.log("Demo", Operations.runTask("MTM"));
    }

    private static Trade findPending(DSConnection ds, String counterparty) {
        for (Trade t : ds.getTrades()) {
            if (t.getCounterparty().equals(counterparty) && Status.PENDING.equals(t.getStatus())) {
                return t;
            }
        }
        return null;
    }

    private static void step(String title) {
        AppLog.log("Demo", "===== " + title + " =====");
    }
}
