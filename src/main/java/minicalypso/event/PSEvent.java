package minicalypso.event;

/**
 * Base de todos los eventos. En Calypso real: com.calypso.tk.event.PSEvent
 * (PS = Publish/Subscribe). Hay decenas: PSEventTrade, PSEventTransfer,
 * PSEventMessage, PSEventPosting, PSEventTask...
 */
public abstract class PSEvent {
    public abstract String describe();
}
