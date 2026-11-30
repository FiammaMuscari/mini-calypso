package minicalypso.core.engine;

import minicalypso.core.Services;

/**
 * Proceso que reacciona a eventos. Al iniciarse se suscribe al EventBus.
 * Los engines no se conocen entre si: solo hablan por eventos.
 */
public interface Engine {

    String getName();

    void start(Services services);
}
