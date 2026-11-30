package minicalypso.core.domain;

/** Acciones de workflow: ESTADO ACTUAL + ACCION = ESTADO NUEVO (segun la configuracion). */
public enum Action {
    NEW, AMEND, VERIFY, CANCEL
}
