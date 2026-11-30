package minicalypso.web.security;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Que rol puede llamar a cada ruta de la API. Lo que no esta en la tabla
 * no existe (se rechaza). Aprobar es solo de SUPERVISOR: ni ADMIN puede.
 */
public final class AccessPolicy {
    private static final Map<String, Set<Role>> RULES = new HashMap<>();

    static {
        RULES.put("/scenario", EnumSet.of(Role.OPERADOR, Role.ADMIN));
        RULES.put("/trade-action", EnumSet.of(Role.OPERADOR, Role.BACKOFFICE, Role.ADMIN));
        RULES.put("/approve", EnumSet.of(Role.SUPERVISOR));
        RULES.put("/add-sdi", EnumSet.of(Role.BACKOFFICE, Role.ADMIN));
        RULES.put("/task", EnumSet.of(Role.BACKOFFICE, Role.ADMIN));
        RULES.put("/eod", EnumSet.of(Role.BACKOFFICE, Role.ADMIN));
        RULES.put("/verify-pending", EnumSet.of(Role.BACKOFFICE, Role.ADMIN));
        RULES.put("/confirm-all", EnumSet.of(Role.BACKOFFICE, Role.ADMIN));
        RULES.put("/shock", EnumSet.of(Role.ADMIN));
        RULES.put("/demo", EnumSet.of(Role.ADMIN));
        RULES.put("/reset", EnumSet.of(Role.ADMIN));
    }

    private AccessPolicy() {}

    public static boolean known(String path) {
        return RULES.containsKey(path);
    }

    public static boolean allowed(String path, Set<Role> roles) {
        Set<Role> needed = RULES.get(path);
        if (needed == null || roles == null) {
            return false;
        }
        for (Role r : roles) {
            if (needed.contains(r)) {
                return true;
            }
        }
        return false;
    }
}
