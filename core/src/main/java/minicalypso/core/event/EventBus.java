package minicalypso.core.event;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/**
 * Publicar / suscribir dentro del proceso (el Event Server de esta plataforma).
 *
 * Los eventos se entregan en orden (FIFO). Si un suscriptor publica otro
 * evento mientras procesa uno, el nuevo se encola y se entrega despues:
 * nunca hay entregas anidadas.
 */
public final class EventBus {

    private record Subscription<T extends PSEvent>(Class<T> type, String subscriber, Consumer<T> handler) {
        void deliver(PSEvent e) {
            if (type.isInstance(e)) {
                handler.accept(type.cast(e));
            }
        }
    }

    private final List<Subscription<?>> subscriptions = new ArrayList<>();
    private final Deque<PSEvent> queue = new ArrayDeque<>();
    private long sequence;
    private boolean dispatching;

    public synchronized <T extends PSEvent> void subscribe(Class<T> type, String subscriber, Consumer<T> handler) {
        subscriptions.add(new Subscription<>(type, subscriber, handler));
    }

    public synchronized void publish(PSEvent event) {
        event.assignId(++sequence);
        queue.addLast(event);
        if (dispatching) {
            return;
        }
        dispatching = true;
        try {
            while (!queue.isEmpty()) {
                PSEvent next = queue.removeFirst();
                for (Subscription<?> s : new ArrayList<>(subscriptions)) {
                    s.deliver(next);
                }
            }
        } finally {
            dispatching = false;
        }
    }

    public synchronized List<String> subscribers() {
        List<String> names = new ArrayList<>();
        for (Subscription<?> s : subscriptions) {
            names.add(s.subscriber() + " <- " + s.type().getSimpleName());
        }
        return names;
    }
}
