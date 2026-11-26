package minicalypso.event;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Bus de eventos. En Calypso real es un proceso aparte (el Event Server)
 * que reparte los eventos a los engines por la red y guarda cuales fueron
 * consumidos: si un engine se cae, al volver procesa los pendientes.
 *
 * Aca es una lista de suscriptores en memoria, sincronica.
 */
public class EventServer {
    private final List<Consumer<PSEvent>> subscribers = new ArrayList<>();
    private long published;

    public void subscribe(Consumer<PSEvent> subscriber) {
        subscribers.add(subscriber);
    }

    public void publish(PSEvent event) {
        published++;
        for (Consumer<PSEvent> s : new ArrayList<>(subscribers)) {
            s.accept(event);
        }
    }

    public long getPublishedCount() { return published; }
}
