package minicalypso.bo;

/**
 * Un mensaje de back office: confirmacion a la contraparte, SWIFT de pago, etc.
 * En Calypso real: com.calypso.tk.bo.BOMessage
 *
 * Lo genera el MessageEngine. El texto final sale de un "template" (plantilla)
 * y luego el SenderEngine lo envia (SWIFT, mail, archivo...).
 */
public class BOMessage {
    private static long nextId = 1;

    private final long id;
    private final long tradeId;
    private final String type;      // ej: CONFIRMATION, PAYMENT_MSG
    private final String receiver;
    private final String body;
    private String status = "PENDING";

    public BOMessage(long tradeId, String type, String receiver, String body) {
        this.id = nextId++;
        this.tradeId = tradeId;
        this.type = type;
        this.receiver = receiver;
        this.body = body;
    }

    public long getId() { return id; }
    public long getTradeId() { return tradeId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return String.format("Message#%d [%s trade=%d para=%s status=%s]%n      \"%s\"",
                id, type, tradeId, receiver, status, body);
    }
}
