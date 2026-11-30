package minicalypso.core.accounting;

import minicalypso.core.Services;

/**
 * Lo que una regla contable puede usar: sus atributos (accounting.NOMBRE.CLAVE)
 * y los servicios de la plataforma.
 */
public final class AccountingContext {
    private final String ruleName;
    private final Services services;

    public AccountingContext(String ruleName, Services services) {
        this.ruleName = ruleName;
        this.services = services;
    }

    public String ruleName() { return ruleName; }
    public Services services() { return services; }

    public String attribute(String key, String defaultValue) {
        return services.domainValues().get("accounting." + ruleName + "." + key, defaultValue);
    }

    /**
     * Par de cuentas configurado como "DEBE/HABER".
     * Por ejemplo: accounting.Trade.Bond.BUY = CARTERA_TITULOS/LIQUIDACIONES_PENDIENTES
     */
    public String[] accounts(String key, String defaultValue) {
        String[] pair = attribute(key, defaultValue).split("/");
        if (pair.length != 2 || pair[0].isBlank() || pair[1].isBlank()) {
            throw new IllegalStateException("Cuentas mal configuradas en accounting." + ruleName + "." + key
                    + " (se espera DEBE/HABER)");
        }
        return new String[]{pair[0].trim(), pair[1].trim()};
    }
}
