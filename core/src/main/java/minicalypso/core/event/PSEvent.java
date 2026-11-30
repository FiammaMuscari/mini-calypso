package minicalypso.core.event;

/**
 * Evento publicado por la plataforma. Cada cambio de un trade o de una
 * transferencia publica uno; los engines se suscriben y reaccionan.
 */
public abstract class PSEvent {
    private long id;

    public long getId() { return id; }

    void assignId(long id) { this.id = id; }

    public abstract String getEventType();

    public abstract long getTradeId();

    public abstract String describe();
}
