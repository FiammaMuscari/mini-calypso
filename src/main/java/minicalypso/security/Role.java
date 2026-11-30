package minicalypso.security;

/**
 * Roles del banco. Cada usuario tiene uno (segregacion de funciones):
 * quien carga una operacion no la aprueba ni la verifica.
 */
public enum Role {
    OPERADOR,    // front office: carga operaciones
    BACKOFFICE,  // verifica, carga SDI, corre tareas y cierres
    SUPERVISOR,  // aprueba operaciones grandes (cuatro ojos)
    ADMIN        // mercado, demo y reinicio del ambiente
}
