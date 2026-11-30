package minicalypso.core.workflow;

import minicalypso.core.Services;
import minicalypso.core.domain.Action;

/**
 * Lo que una regla puede usar: sus atributos de configuracion
 * (rule.NOMBRE.ATRIBUTO en domain values) y los servicios de la plataforma.
 */
public final class RuleContext {
    private final String ruleName;
    private final Action action;
    private final Services services;

    public RuleContext(String ruleName, Action action, Services services) {
        this.ruleName = ruleName;
        this.action = action;
        this.services = services;
    }

    public String ruleName() { return ruleName; }
    public Action action() { return action; }
    public Services services() { return services; }

    public String attribute(String key, String defaultValue) {
        return services.domainValues().get("rule." + ruleName + "." + key, defaultValue);
    }
}
