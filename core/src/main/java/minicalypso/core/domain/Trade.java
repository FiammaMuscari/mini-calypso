package minicalypso.core.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Una operacion. Contraparte, libro, fechas y estado son comunes a todos los
 * productos; lo especifico vive en el Product.
 *
 * El estado no se cambia a mano: lo cambia el WorkflowEngine al aplicar una accion.
 */
public class Trade {
    private long id;
    private int version;
    private final Product product;
    private final String counterparty;
    private final String book;
    private final Direction direction;
    private BigDecimal quantity;
    private BigDecimal price;
    private final LocalDate tradeDate;
    private LocalDate settleDate;
    private TradeStatus status = TradeStatus.NONE;

    public Trade(Product product, String counterparty, String book, Direction direction,
                 BigDecimal quantity, BigDecimal price, LocalDate tradeDate, LocalDate settleDate) {
        this.product = Objects.requireNonNull(product, "product");
        this.counterparty = counterparty;
        this.book = book;
        this.direction = Objects.requireNonNull(direction, "direction");
        this.quantity = quantity;
        this.price = price;
        this.tradeDate = tradeDate;
        this.settleDate = settleDate;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public Product getProduct() { return product; }
    public String getCounterparty() { return counterparty; }
    public String getBook() { return book; }
    public Direction getDirection() { return direction; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getPrice() { return price; }
    public LocalDate getTradeDate() { return tradeDate; }
    public LocalDate getSettleDate() { return settleDate; }
    public TradeStatus getStatus() { return status; }
    public void setStatus(TradeStatus status) { this.status = status; }

    /** Campos que se pueden corregir con la accion AMEND. */
    public void amend(BigDecimal quantity, BigDecimal price, LocalDate settleDate) {
        this.quantity = quantity;
        this.price = price;
        this.settleDate = settleDate;
    }

    public BigDecimal cashAmount() {
        return product.cashAmount(quantity, price);
    }

    public String getCurrency() {
        return product.getCurrency();
    }

    public Trade copy() {
        Trade t = new Trade(product, counterparty, book, direction, quantity, price, tradeDate, settleDate);
        t.id = id;
        t.version = version;
        t.status = status;
        return t;
    }

    @Override
    public String toString() {
        return String.format("Trade %d v%d [%s %s %s %s x %s, %s, %s]", id, version, status, direction,
                product.getType(), product.getKey(), quantity.toPlainString(), price.toPlainString(), counterparty);
    }
}
