package minicalypso.event;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Bus de eventos. En Calypso real es un proceso aparte (el Event Server)
 * que reparte los eventos a los engines por la red y guarda cuales
 * fueron consumidos (si un engine se cae, al volver procesa los pendientes).
 *
 * Aca es una lista de suscriptores en memoria.
 */
public class EventServer {
    private final List<Consumer<PSEventTrade>> subscribers = new ArrayList<>();

    public void subscribe(Consumer<PSEventTrade> subscriber) {
        subscribers.add(subscriber);
    }

    public void publish(PSEventTrade event) {
        for (Consumer<PSEventTrade> s : subscribers) {
            s.accept(event);
        }
    }
}
