package minicalypso.engine;

import minicalypso.event.PSEventTrade;
import minicalypso.service.DSConnection;

/**
 * Base de los engines. En Calypso real: com.calypso.engine.Engine
 *
 * Un engine es un proceso que corre aparte, se suscribe a ciertos eventos
 * y reacciona. Ejemplos reales: TransferEngine, MessageEngine, SenderEngine,
 * AccountingEngine, LiquidationEngine, CreEngine.
 */
public abstract class Engine {
    private final String name;

    protected Engine(String name) {
        this.name = name;
    }

    public void start() {
        DSConnection.getDefault().getEventServer().subscribe(this::process);
        System.out.println("  [" + name + "] iniciado y suscripto a eventos de trade");
    }

    protected void log(String msg) {
        System.out.println("  [" + name + "] " + msg);
    }

    protected abstract void process(PSEventTrade event);
}
