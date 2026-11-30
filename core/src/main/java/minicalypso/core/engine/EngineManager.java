package minicalypso.core.engine;

import minicalypso.core.Services;
import minicalypso.core.extension.Area;

import java.util.ArrayList;
import java.util.List;

/** Arranca los engines configurados en "engines", en ese orden. */
public final class EngineManager {
    private final List<Engine> engines = new ArrayList<>();

    public EngineManager(Services services) {
        for (String name : services.domainValues().list("engines")) {
            Engine e = services.extensions().newInstance(Area.ENGINE, name, Engine.class);
            e.start(services);
            engines.add(e);
        }
    }

    public List<String> names() {
        List<String> out = new ArrayList<>();
        for (Engine e : engines) {
            out.add(e.getName());
        }
        return out;
    }
}
