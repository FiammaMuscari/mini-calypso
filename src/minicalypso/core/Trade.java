package minicalypso.core;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Una operacion (trade). En Calypso real: com.calypso.tk.core.Trade
 *
 * Todo en Calypso gira alrededor del Trade: tiene un producto, una contraparte,
 * un book (cartera), un status dentro de un workflow y "keywords" (campos libres
 * clave/valor que los bancos usan muchisimo para guardar datos custom).
 */
public class Trade {
    private long id;
    private String product;        // ej: "Bond", "FX", "Swap"  (en Calypso es un objeto Product)
    private String counterparty;   // contraparte (en Calypso: LegalEntity)
    private String book;           // cartera donde se registra
    private String currency;
    private double quantity;       // nominal / cantidad
    private double price;
    private LocalDate settleDate;  // fecha de liquidacion
    private String status = Status.NONE;
    private final Map<String, String> keywords = new HashMap<>();

    public Trade(String product, String counterparty, String book, String currency,
                 double quantity, double price, LocalDate settleDate) {
        this.product = product;
        this.counterparty = counterparty;
        this.book = book;
        this.currency = currency;
        this.quantity = quantity;
        this.price = price;
        this.settleDate = settleDate;
    }

    /** Monto a liquidar = cantidad x precio. */
    public double getSettlementAmount() {
        return quantity * price;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getProduct() { return product; }
    public String getCounterparty() { return counterparty; }
    public String getBook() { return book; }
    public String getCurrency() { return currency; }
    public double getQuantity() { return quantity; }
    public double getPrice() { return price; }
    public LocalDate getSettleDate() { return settleDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getKeyword(String name) { return keywords.get(name); }
    public void addKeyword(String name, String value) { keywords.put(name, value); }

    @Override
    public String toString() {
        return String.format("Trade#%d [%s %s %,.0f @ %.2f cpty=%s book=%s status=%s kw=%s]",
                id, product, currency, quantity, price, counterparty, book, status, keywords);
    }
}
