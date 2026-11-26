package minicalypso.engine;

import minicalypso.core.AppLog;
import minicalypso.event.PSEvent;
import minicalypso.service.DSConnection;

/**
 * Base de los engines. En Calypso real: com.calypso.engine.Engine
 *
 * Un engine es un proceso que corre aparte, se suscribe a ciertos tipos de
 * evento y reacciona. Ejemplos reales: TransferEngine, MessageEngine,
 * SenderEngine, AccountingEngine, LiquidationEngine, CreEngine.
 */
public abstract class Engine {
    private final String name;

    protected Engine(String name) {
        this.name = name;
    }

    public void start() {
        DSConnection.getDefault().getEventServer().subscribe(this::onEvent);
        log("iniciado");
    }

    public String getName() { return name; }

    protected void log(String msg) {
        AppLog.log(name, msg);
    }

    protected abstract void onEvent(PSEvent event);
}
