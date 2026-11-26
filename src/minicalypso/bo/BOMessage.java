package minicalypso.bo;

/**
 * Un mensaje de back office: confirmacion al cliente, aviso de cancelacion,
 * orden de pago (MT103 por SWIFT o transferencia local).
 * En Calypso real: com.calypso.tk.bo.BOMessage
 *
 * Lo genera el MessageEngine. El texto real sale de un "template" y el
 * SenderEngine lo envia (SWIFT, mail, archivo...).
 */
public class BOMessage {
    private long id;
    private final long tradeId;
    private final long transferId;
    private final String type;      // CONFIRMATION, CANCELLATION, MT103, TRANSFERENCIA_LOCAL
    private final String receiver;
    private final String body;
    private String status;

    public BOMessage(long tradeId, long transferId, String type, String receiver, String body, String status) {
        this.tradeId = tradeId;
        this.transferId = transferId;
        this.type = type;
        this.receiver = receiver;
        this.body = body;
        this.status = status;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getTradeId() { return tradeId; }
    public long getTransferId() { return transferId; }
    public String getType() { return type; }
    public String getReceiver() { return receiver; }
    public String getBody() { return body; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return String.format("Message#%d [%s trade=%d para=%s status=%s] %s",
                id, type, tradeId, receiver, status, body);
    }
}
