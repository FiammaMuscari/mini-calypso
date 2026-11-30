package minicalypso.core.persistence;

import minicalypso.core.domain.Direction;
import minicalypso.core.domain.FXSpot;
import minicalypso.core.domain.Product;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Persistencia de trades. */
public final class TradeDao {
    private static final String COLUMNS = "trade_id, trade_version, product_type, product_key, counterparty, book,"
            + " direction, quantity, price, currency, trade_date, settle_date, status";

    /** Posicion neta de un libro en un producto (compras menos ventas de trades verificados). */
    public record Position(String book, String productType, String productKey, BigDecimal quantity) {}

    private final Database db;
    private final ReferenceDao reference;

    public TradeDao(Database db, ReferenceDao reference) {
        this.db = db;
        this.reference = reference;
    }

    /** Inserta (asignando id) o actualiza. */
    public Trade save(Trade t) {
        if (t.getId() == 0) {
            t.setId(db.nextValue("seq_trade"));
        }
        db.update("MERGE INTO trade (" + COLUMNS + ") KEY (trade_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", ps -> {
            ps.setLong(1, t.getId());
            ps.setInt(2, t.getVersion());
            ps.setString(3, t.getProduct().getType());
            ps.setString(4, t.getProduct().getKey());
            ps.setString(5, t.getCounterparty());
            ps.setString(6, t.getBook());
            ps.setString(7, t.getDirection().name());
            ps.setBigDecimal(8, t.getQuantity());
            ps.setBigDecimal(9, t.getPrice());
            ps.setString(10, t.getCurrency());
            ps.setDate(11, Date.valueOf(t.getTradeDate()));
            ps.setDate(12, Date.valueOf(t.getSettleDate()));
            ps.setString(13, t.getStatus().name());
        });
        return t;
    }

    public Optional<Trade> find(long id) {
        return db.queryOne("SELECT " + COLUMNS + " FROM trade WHERE trade_id = ?", ps -> ps.setLong(1, id), this::map);
    }

    public List<Trade> findAll() {
        return db.query("SELECT " + COLUMNS + " FROM trade ORDER BY trade_id", this::map);
    }

    public List<Trade> findByStatus(TradeStatus status) {
        return db.query("SELECT " + COLUMNS + " FROM trade WHERE status = ? ORDER BY trade_id",
                ps -> ps.setString(1, status.name()), this::map);
    }

    /**
     * Suma del efectivo de los trades verificados de una contraparte en una
     * moneda, sin contar un trade (el que se esta evaluando).
     */
    public BigDecimal verifiedCashExposure(String counterparty, String currency, long excludeTradeId) {
        return db.queryOne("SELECT COALESCE(SUM(CASE WHEN product_type = 'Bond' THEN quantity * price / 100"
                        + " ELSE quantity * price END), 0)"
                        + " FROM trade WHERE counterparty = ? AND currency = ? AND status = 'VERIFIED' AND trade_id <> ?",
                ps -> {
                    ps.setString(1, counterparty);
                    ps.setString(2, currency);
                    ps.setLong(3, excludeTradeId);
                },
                rs -> rs.getBigDecimal(1)).orElse(BigDecimal.ZERO);
    }

    public List<Position> positions() {
        return db.query("SELECT book, product_type, product_key,"
                        + " SUM(CASE WHEN direction = 'BUY' THEN quantity ELSE -quantity END) AS qty"
                        + " FROM trade WHERE status = 'VERIFIED'"
                        + " GROUP BY book, product_type, product_key ORDER BY book, product_key",
                rs -> new Position(rs.getString("book"), rs.getString("product_type"), rs.getString("product_key"),
                        rs.getBigDecimal("qty")));
    }

    private Trade map(ResultSet rs) throws SQLException {
        Trade t = new Trade(product(rs.getString("product_type"), rs.getString("product_key")),
                rs.getString("counterparty"), rs.getString("book"), Direction.valueOf(rs.getString("direction")),
                rs.getBigDecimal("quantity"), rs.getBigDecimal("price"),
                rs.getDate("trade_date").toLocalDate(), rs.getDate("settle_date").toLocalDate());
        t.setId(rs.getLong("trade_id"));
        t.setVersion(rs.getInt("trade_version"));
        t.setStatus(TradeStatus.valueOf(rs.getString("status")));
        return t;
    }

    private Product product(String type, String key) {
        switch (type) {
            case "Bond":
                return reference.findBond(key).orElseThrow(() -> new DataAccessException("Bono inexistente: " + key));
            case "FXSpot":
                return FXSpot.parse(key);
            default:
                throw new DataAccessException("Tipo de producto desconocido: " + type);
        }
    }
}
