package minicalypso.sme;

import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.service.DSConnection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * Soluciones tipicas que un banco le ofrece a una pyme, cada una como un
 * escenario que carga (NEW) y verifica (VERIFY) uno o mas trades.
 * Algunos estan pensados para FALLAR y mostrar como actuan las reglas.
 */
public final class SmeScenarios {

    public static final class Scenario {
        public final String id;
        public final String client;
        public final String title;
        public final String need;
        public final String solution;
        public final String lesson;
        private final Supplier<List<Trade>> builder;

        Scenario(String id, String client, String title, String need, String solution, String lesson,
                 Supplier<List<Trade>> builder) {
            this.id = id;
            this.client = client;
            this.title = title;
            this.need = need;
            this.solution = solution;
            this.lesson = lesson;
            this.builder = builder;
        }
    }

    private static final List<Scenario> ALL = Collections.unmodifiableList(Arrays.asList(
            new Scenario("importador-forward", "IMPORTADORA_DEL_SUR",
                    "Cobertura de importación",
                    "Tiene que pagarle USD 50.000 a un proveedor en 90 días y le preocupa que suba el dólar.",
                    "FX Forward: el cliente compra USD 50.000 a 90 días a un tipo de cambio fijado hoy.",
                    "El forward es más caro que el spot porque el peso paga más tasa que el dólar (paridad de tasas).",
                    () -> one(TradeFactory.fx("IMPORTADORA_DEL_SUR", true, "USD", 50_000, 90, null))),

            new Scenario("importador-spot", "IMPORTADORA_DEL_SUR",
                    "Pago a proveedor del exterior",
                    "Tiene que pagar hoy una factura de USD 10.000.",
                    "FX Spot: compra USD 10.000 con liquidación T+2.",
                    "Al liquidar, el banco le paga USD por SWIFT: el MessageEngine genera un MT103.",
                    () -> one(TradeFactory.fx("IMPORTADORA_DEL_SUR", true, "USD", 10_000, 2, null))),

            new Scenario("exportador-forward", "EXPORTADORA_PATAGONIA",
                    "Cobertura de exportación",
                    "Va a cobrar USD 80.000 de una exportación en 60 días y quiere asegurarse el tipo de cambio.",
                    "FX Forward: el cliente vende USD 80.000 a 60 días.",
                    "Supera el umbral de USD 75.000: queda PENDING hasta que un supervisor lo apruebe (control four-eyes).",
                    () -> one(TradeFactory.fx("EXPORTADORA_PATAGONIA", false, "USD", 80_000, 60, null))),

            new Scenario("plazo-fijo", "PANADERIA_LA_ESPIGA",
                    "Colocar excedente de caja",
                    "Le sobran ARS 20.000.000 este mes y quiere que le rindan.",
                    "Plazo fijo a 30 días al 32% TNA.",
                    "No consume límite de crédito porque el deudor es el banco. Al vencer, el banco paga capital + interés.",
                    () -> one(TradeFactory.termDeposit("PANADERIA_LA_ESPIGA", "ARS", 20_000_000, 0.32, 30))),

            new Scenario("prestamo", "TALLER_METALURGICO",
                    "Préstamo para comprar una máquina",
                    "Necesita ARS 60.000.000 y quiere pagarlo en 6 cuotas.",
                    "Préstamo a 6 cuotas mensuales, sistema alemán, 45% TNA.",
                    "Genera 13 transfers: el desembolso más capital e interés de cada cuota. El netting junta capital + interés de cada cuota en un solo cobro.",
                    () -> one(TradeFactory.loan("TALLER_METALURGICO", "ARS", 60_000_000, 0.45, 6))),

            new Scenario("prestamo-excede", "TALLER_METALURGICO",
                    "Segundo préstamo (excede el límite)",
                    "Pide otro préstamo de ARS 80.000.000.",
                    "Préstamo a 12 cuotas mensuales, 45% TNA.",
                    "El límite del taller es USD 100.000 y ya usa unos USD 57.000: la regla CheckCreditLimit lo rechaza.",
                    () -> one(TradeFactory.loan("TALLER_METALURGICO", "ARS", 80_000_000, 0.45, 12))),

            new Scenario("sin-sdi", "CAFE_EL_PUERTO",
                    "Primera compra de dólares",
                    "Quiere comprar USD 5.000, pero nunca operó en dólares con el banco.",
                    "FX Spot: compra USD 5.000.",
                    "No tiene SDI en USD, así que CheckSDI lo rechaza. Back office carga la SDI y se vuelve a verificar.",
                    () -> one(TradeFactory.fx("CAFE_EL_PUERTO", true, "USD", 5_000, 2, null))),

            new Scenario("netting", "EXPORTADORA_PATAGONIA",
                    "Cobro y pago el mismo día",
                    "El mismo día cobra USD 30.000 de un cliente del exterior y paga USD 12.000 a un proveedor.",
                    "Dos FX Spot: vende USD 30.000 y compra USD 12.000, ambos T+2.",
                    "El NettingTask los junta: se mueve un solo transfer neto en USD y otro en ARS.",
                    () -> Arrays.asList(
                            TradeFactory.fx("EXPORTADORA_PATAGONIA", false, "USD", 30_000, 2, null),
                            TradeFactory.fx("EXPORTADORA_PATAGONIA", true, "USD", 12_000, 2, null)))
    ));

    private SmeScenarios() {}

    public static List<Scenario> all() { return ALL; }

    public static Scenario find(String id) {
        for (Scenario s : ALL) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }

    /** Carga y verifica los trades del escenario. Devuelve un resumen legible. */
    public static List<String> run(String id) {
        List<String> out = new ArrayList<>();
        Scenario s = find(id);
        if (s == null) {
            out.add("Escenario inexistente: " + id);
            return out;
        }
        DSConnection ds = DSConnection.getDefault();
        out.add(s.title + " (" + s.client + ")");
        for (Trade t : s.builder.get()) {
            List<String> errors = ds.applyAction(t, Status.NEW);
            if (!errors.isEmpty()) {
                out.add("No se pudo cargar: " + String.join(" | ", errors));
                continue;
            }
            errors = ds.applyAction(t, Status.VERIFY);
            if (errors.isEmpty()) {
                out.add("Trade " + t.getId() + " VERIFIED: " + t.getProduct().describe());
            } else {
                out.add("Trade " + t.getId() + " quedó PENDING: " + String.join(" | ", errors));
            }
        }
        return out;
    }

    private static List<Trade> one(Trade t) {
        return new ArrayList<>(Collections.singletonList(t));
    }
}
