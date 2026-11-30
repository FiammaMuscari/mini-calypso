package minicalypso.core.persistence;

import minicalypso.core.event.PSEvent;

import java.util.List;

/** Registro de todos los eventos publicados (tabla ps_event). Es lo que mira soporte. */
public final class EventDao {
    private final Database db;

    public EventDao(Database db) {
        this.db = db;
    }

    public void save(PSEvent e) {
        String detail = e.describe();
        db.update("INSERT INTO ps_event (event_id, event_type, trade_id, detail) VALUES (?, ?, ?, ?)", ps -> {
            ps.setLong(1, e.getId());
            ps.setString(2, e.getEventType());
            ps.setLong(3, e.getTradeId());
            ps.setString(4, detail.length() > 200 ? detail.substring(0, 200) : detail);
        });
    }

    public List<String> findByTrade(long tradeId) {
        return db.query("SELECT event_type, detail FROM ps_event WHERE trade_id = ? ORDER BY event_id",
                ps -> ps.setLong(1, tradeId), rs -> rs.getString("event_type") + ": " + rs.getString("detail"));
    }

    /** Ultimos eventos publicados, del mas nuevo al mas viejo. */
    public record EventRow(long id, String type, long tradeId, String detail) {}

    public List<EventRow> latest(int limit) {
        return db.query("SELECT event_id, event_type, trade_id, detail FROM ps_event ORDER BY event_id DESC LIMIT ?",
                ps -> ps.setInt(1, limit),
                rs -> new EventRow(rs.getLong("event_id"), rs.getString("event_type"), rs.getLong("trade_id"),
                        rs.getString("detail")));
    }

    public int count() {
        return db.queryOne("SELECT COUNT(*) FROM ps_event", ps -> { }, rs -> rs.getInt(1)).orElse(0);
    }
}
