package minicalypso.core.extension;

/**
 * Puntos de extension de la plataforma. Cada area define donde se busca la
 * clase y con que sufijo:
 *
 *   nombre "CheckLimit" en WORKFLOW  ->  customx.workflow.CheckLimitRule
 *                                        minicalypso.core.workflow.rules.CheckLimitRule
 */
public enum Area {
    WORKFLOW("workflow", "workflow.rules", "Rule"),
    ACCOUNTING("accounting", "accounting.rules", "AccountingRule"),
    SCHEDULING("scheduling", "scheduling.tasks", "Task"),
    ENGINE("engine", "engine", "Engine");

    private final String customPackage;
    private final String corePackage;
    private final String suffix;

    Area(String customPackage, String corePackage, String suffix) {
        this.customPackage = customPackage;
        this.corePackage = corePackage;
        this.suffix = suffix;
    }

    public String customClassName(String name) {
        return ExtensionLoader.CUSTOM_ROOT + "." + customPackage + "." + name + suffix;
    }

    public String coreClassName(String name) {
        return ExtensionLoader.CORE_ROOT + "." + corePackage + "." + name + suffix;
    }
}
