package minicalypso.core;

import minicalypso.product.Product;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Una operacion (trade). En Calypso real: com.calypso.tk.core.Trade
 *
 * El Trade es el "sobre" comun a todas las operaciones: contraparte, book,
 * fecha, status y keywords. Lo especifico de cada operacion (un forward,
 * un plazo fijo, un prestamo) vive en el Product, igual que en Calypso
 * (trade.getProduct() devuelve un FXForward, un Loan, etc.).
 *
 * Las keywords son campos libres clave/valor: los bancos las usan muchisimo
 * para guardar datos custom sin tocar el modelo.
 */
public class Trade {
    private long id;
    private final Product product;
    private final String counterparty;   // en Calypso: LegalEntity
    private final String book;           // cartera donde se registra
    private final LocalDate tradeDate;
    private String status = Status.NONE;
    private final Map<String, String> keywords = new LinkedHashMap<>();

    public Trade(Product product, String counterparty, String book, LocalDate tradeDate) {
        this.product = product;
        this.counterparty = counterparty;
        this.book = book;
        this.tradeDate = tradeDate;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public Product getProduct() { return product; }
    public String getCounterparty() { return counterparty; }
    public String getBook() { return book; }
    public LocalDate getTradeDate() { return tradeDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    /** Moneda principal del producto. */
    public String getCurrency() { return product.getCurrency(); }

    /** Nominal en la moneda principal. */
    public double getNotional() { return product.getNotional(); }

    public String getKeyword(String name) { return keywords.get(name); }
    public void addKeyword(String name, String value) { keywords.put(name, value); }
    public Map<String, String> getKeywords() { return Collections.unmodifiableMap(keywords); }

    @Override
    public String toString() {
        return String.format("Trade#%d [%s cpty=%s status=%s] %s",
                id, product.getType(), counterparty, status, product.describe());
    }
}
