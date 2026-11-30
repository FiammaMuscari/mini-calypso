package minicalypso.web.security;

/**
 * Roles del banco. Cada usuario tiene uno y solo puede hacer lo de su rol
 * (segregacion de funciones): quien carga una operacion no la aprueba.
 */
public enum Role {
    OPERADOR,    // front office: carga operaciones
    BACKOFFICE,  // verifica, carga SDI, corre tareas y cierres
    SUPERVISOR,  // aprueba operaciones grandes (cuatro ojos)
    ADMIN        // mercado, demo y reinicio del ambiente
}
