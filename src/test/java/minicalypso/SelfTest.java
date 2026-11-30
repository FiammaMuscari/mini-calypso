package minicalypso;

import minicalypso.app.Bootstrap;
import minicalypso.app.Operations;
import minicalypso.bo.BOMessage;
import minicalypso.bo.BOTransfer;
import minicalypso.core.AppLog;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;
import minicalypso.product.Cashflow;
import minicalypso.product.Loan;
import minicalypso.scheduling.NettingTask;
import minicalypso.service.DSConnection;
import minicalypso.sme.SmeScenarios;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Tests automaticos sin librerias (para no depender de Maven/JUnit).
 * Cada test arma su propio ambiente con Bootstrap.setup().
 * Las corre DomainTest con JUnit: si alguna falla, el build queda en rojo.
 */
public final class SelfTest {
    private static int passed;
    private static int failed;

    private SelfTest() {}

    /** Corre todas las verificaciones del dominio y devuelve cuantas fallaron. */
    public static int runAll() {
        passed = 0;
        failed = 0;
        AppLog.setEcho(false);
        System.out.println("Corriendo tests del dominio...");
        forwardIsAboveSpot();
        loanCashflows();
        scenariosAndRuleRejections();
        creditLimit();
        nettingSettlementAndAccounting();
        devaluationShockChangesNpv();
        cancelGeneratesMessagesAndCancelsTransfers();
        termDepositMatures();
        csvImport();
        System.out.println();
        System.out.println(passed + " OK, " + failed + " fallidos");
        return failed;
    }

    private static void forwardIsAboveSpot() {
        DSConnection ds = Bootstrap.setup();
        PricingEnv env = ds.getPricingEnv();
        double spot = env.spot("USD", "ARS");
        double fwd90 = env.forward("USD", "ARS", ds.getValDate(), ds.getValDate().plusDays(90));
        check(spot == 1050, "spot USD/ARS = 1050");
        check(fwd90 > spot, "forward a 90 dias mayor que el spot (tasa ARS > tasa USD)");
    }

    private static void loanCashflows() {
        Loan loan = new Loan("ARS", 60_000_000, 0.45, Bootstrap.START, 6);
        List<Cashflow> flows = loan.generateCashflows();
        double principalBack = flows.stream()
                .filter(c -> "PRINCIPAL".equals(c.getType()) && c.getAmount() > 0)
                .mapToDouble(Cashflow::getAmount).sum();
        double firstInterest = flows.get(2).getAmount();
        check(flows.size() == 13, "prestamo de 6 cuotas genera 13 cashflows");
        check(flows.get(0).getAmount() == -60_000_000, "primer cashflow es el desembolso");
        check(Math.abs(principalBack - 60_000_000) < 0.01, "las cuotas devuelven todo el capital");
        check(Math.abs(firstInterest - 60_000_000 * 0.45 * 30 / 365.0) < 0.01, "interes de la primera cuota = capital x TNA x 30/365");
        check(loan.getOutstanding(Bootstrap.START.plusMonths(3)) == 30_000_000, "despues de 3 cuotas debe la mitad");
    }

    private static void scenariosAndRuleRejections() {
        DSConnection ds = Bootstrap.setup();
        for (SmeScenarios.Scenario s : SmeScenarios.all()) {
            SmeScenarios.run(s.id);
        }
        check(ds.getTrades().size() == 9, "8 escenarios cargan 9 trades");
        Trade importer = find(ds, "IMPORTADORA_DEL_SUR", "FXForward");
        check(importer != null && Status.VERIFIED.equals(importer.getStatus()), "forward del importador VERIFIED");
        check(importer != null && "SME".equals(importer.getKeyword("Segment")), "SetSegment puso la keyword Segment=SME");

        Trade exporter = find(ds, "EXPORTADORA_PATAGONIA", "FXForward");
        check(exporter != null && Status.PENDING.equals(exporter.getStatus()), "forward del exportador queda PENDING por falta de aprobacion");
        Operations.approve(exporter.getId(), "test");
        check(ds.applyAction(exporter, Status.VERIFY).isEmpty(), "con Approver, el exportador se verifica");

        Trade cafe = find(ds, "CAFE_EL_PUERTO", "FXSpot");
        check(cafe != null && Status.PENDING.equals(cafe.getStatus()), "el cafe queda PENDING por falta de SDI en USD");
        check(!ds.applyAction(cafe, Status.VERIFY).isEmpty(), "reintentar sin SDI sigue fallando");
        Operations.addSdi("CAFE_EL_PUERTO", "USD");
        check(ds.applyAction(cafe, Status.VERIFY).isEmpty(), "con SDI cargada, el cafe se verifica");

        Trade loan = find(ds, "TALLER_METALURGICO", "Loan");
        check(loan != null && ds.getTransfers(loan.getId()).size() == 13, "el prestamo genera 13 transfers");
        check(ds.getAllMessages().stream().anyMatch(m -> "CONFIRMATION".equals(m.getType())), "se generan confirmaciones");
    }

    private static void creditLimit() {
        DSConnection ds = Bootstrap.setup();
        SmeScenarios.run("prestamo");
        List<String> out = SmeScenarios.run("prestamo-excede");
        long pending = ds.getTrades().stream().filter(t -> Status.PENDING.equals(t.getStatus())).count();
        check(pending == 1, "el segundo prestamo queda PENDING");
        check(out.toString().contains("CheckCreditLimit"), "el motivo es CheckCreditLimit");
        check(Math.abs(ds.exposureUsd("TALLER_METALURGICO") - 60_000_000 / 1050.0) < 0.01,
                "la exposicion del taller es solo el primer prestamo");
    }

    private static void nettingSettlementAndAccounting() {
        DSConnection ds = Bootstrap.setup();
        SmeScenarios.run("netting");
        SmeScenarios.run("importador-spot");
        new NettingTask().process(ds.getValDate());

        List<BOTransfer> usdNet = ds.getAllTransfers().stream()
                .filter(t -> "NET".equals(t.getType()) && "USD".equals(t.getCurrency()))
                .collect(Collectors.toList());
        check(usdNet.size() == 1, "un solo transfer neto en USD para el exportador");
        check(usdNet.size() == 1 && usdNet.get(0).getAmount() == 18_000
                        && BOTransfer.RECEIVE.equals(usdNet.get(0).getDirection()),
                "neto USD = cobra 30.000 - paga 12.000 = cobra 18.000");
        long nettedOriginals = ds.getAllTransfers().stream().filter(t -> BOTransfer.NETTED.equals(t.getStatus())).count();
        check(nettedOriginals == 4, "los 4 transfers originales del exportador quedan NETTED");

        Operations.endOfDay(3);
        long pending = ds.getAllTransfers().stream().filter(t -> BOTransfer.PENDING.equals(t.getStatus())).count();
        check(pending == 0, "despues de T+2 no quedan transfers pendientes");
        check(ds.getPostings().size() == 4, "4 asientos: 2 netos del exportador + 2 del importador");
        List<String> types = ds.getAllMessages().stream().map(BOMessage::getType).collect(Collectors.toList());
        check(types.contains("MT103"), "el pago en USD al importador genera un MT103");
        check(types.contains("TRANSFERENCIA_LOCAL"), "el pago neto en ARS al exportador genera una transferencia local");
        long matured = ds.getTrades().stream().filter(t -> Status.MATURED.equals(t.getStatus())).count();
        check(matured == 3, "los 3 spots vencen al liquidarse");
    }

    private static void devaluationShockChangesNpv() {
        DSConnection ds = Bootstrap.setup();
        SmeScenarios.run("importador-forward");
        Trade t = ds.getTrades().get(0);
        Operations.runTask("MTM");
        double before = ds.getMeasures(t.getId()).get("NPV_USD");
        Operations.shockArs(10);
        double after = ds.getMeasures(t.getId()).get("NPV_USD");
        check(before > 0, "recien pactado, el banco gana el margen (NPV > 0)");
        check(after < 0, "si el peso se devalua 10%, el banco (que vendio dolares) pierde: el importador quedo cubierto");
    }

    private static void cancelGeneratesMessagesAndCancelsTransfers() {
        DSConnection ds = Bootstrap.setup();
        SmeScenarios.run("importador-forward");
        Trade t = ds.getTrades().get(0);
        check(ds.applyAction(t, Status.CANCEL).isEmpty(), "se puede cancelar un trade VERIFIED");
        check(ds.getTransfers(t.getId()).stream().allMatch(x -> BOTransfer.CANCELED.equals(x.getStatus())),
                "sus transfers quedan CANCELED");
        check(ds.getAllMessages().stream().anyMatch(m -> "CANCELLATION".equals(m.getType())), "se genera el mensaje de cancelacion");
        check(!ds.applyAction(t, Status.VERIFY).isEmpty(), "no se puede verificar un trade cancelado");
        check(ds.exposureUsd("IMPORTADORA_DEL_SUR") == 0, "un trade cancelado no consume limite");
    }

    private static void termDepositMatures() {
        DSConnection ds = Bootstrap.setup();
        SmeScenarios.run("plazo-fijo");
        Trade t = ds.getTrades().get(0);
        check(ds.exposureUsd("PANADERIA_LA_ESPIGA") == 0, "el plazo fijo no consume limite de credito");
        Operations.endOfDay(31);
        check(Status.MATURED.equals(t.getStatus()), "a los 30 dias el plazo fijo queda MATURED");
        check(ds.getTransfers(t.getId()).stream().allMatch(x -> BOTransfer.SETTLED.equals(x.getStatus())
                        || BOTransfer.NETTED.equals(x.getStatus())),
                "todos sus transfers se liquidaron (o se netearon)");
        check(!ds.getPostings().isEmpty(), "se generaron asientos contables");
    }

    private static void csvImport() {
        DSConnection ds = Bootstrap.setup();
        String result = Operations.runTask("IMPORT");
        long fromCsv = ds.getTrades().stream().filter(t -> "CSV".equals(t.getKeyword("Source"))).count();
        check(fromCsv == 4, "se importan las 4 lineas validas del CSV");
        check(result.contains("errores"), "las 2 lineas invalidas se informan como error");
        Operations.verifyAllPending();
        long verified = ds.getTrades().stream().filter(t -> Status.VERIFIED.equals(t.getStatus())).count();
        check(verified == 4, "los 4 trades importados se verifican");
    }

    private static Trade find(DSConnection ds, String counterparty, String type) {
        for (Trade t : ds.getTrades()) {
            if (t.getCounterparty().equals(counterparty) && t.getProduct().getType().equals(type)) {
                return t;
            }
        }
        return null;
    }

    private static void check(boolean condition, String name) {
        if (condition) {
            passed++;
            System.out.println("  OK    " + name);
        } else {
            failed++;
            System.out.println("  FALLA " + name);
        }
    }
}
