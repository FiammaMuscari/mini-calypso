package minicalypso.core.persistence;

import minicalypso.core.bo.Transfer;
import minicalypso.core.domain.SettlementFlow.FlowDirection;
import minicalypso.core.domain.SettlementFlow.FlowType;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Persistencia de transferencias (tabla bo_transfer). */
public final class TransferDao {
    private static final String COLUMNS = "transfer_id, trade_id, transfer_type, direction, asset, amount, value_date, status";

    private final Database db;

    public TransferDao(Database db) {
        this.db = db;
    }

    public Transfer save(Transfer t) {
        if (t.getId() == 0) {
            t.setId(db.nextValue("seq_transfer"));
        }
        db.update("MERGE INTO bo_transfer (" + COLUMNS + ") KEY (transfer_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", ps -> {
            ps.setLong(1, t.getId());
            ps.setLong(2, t.getTradeId());
            ps.setString(3, t.getType().name());
            ps.setString(4, t.getDirection().name());
            ps.setString(5, t.getAsset());
            ps.setBigDecimal(6, t.getAmount());
            ps.setDate(7, Date.valueOf(t.getValueDate()));
            ps.setString(8, t.getStatus().name());
        });
        return t;
    }

    public List<Transfer> findByTrade(long tradeId) {
        return db.query("SELECT " + COLUMNS + " FROM bo_transfer WHERE trade_id = ? ORDER BY transfer_id",
                ps -> ps.setLong(1, tradeId), TransferDao::map);
    }

    /** Pendientes con fecha valor hasta el dia indicado: lo que liquida el cierre. */
    public List<Transfer> findPendingUntil(LocalDate date) {
        return db.query("SELECT " + COLUMNS + " FROM bo_transfer WHERE status = 'PENDING' AND value_date <= ?"
                + " ORDER BY value_date, transfer_id", ps -> ps.setDate(1, Date.valueOf(date)), TransferDao::map);
    }

    public List<Transfer> findAll() {
        return db.query("SELECT " + COLUMNS + " FROM bo_transfer ORDER BY transfer_id", TransferDao::map);
    }

    private static Transfer map(ResultSet rs) throws SQLException {
        Transfer t = new Transfer(rs.getLong("trade_id"), FlowType.valueOf(rs.getString("transfer_type")),
                FlowDirection.valueOf(rs.getString("direction")), rs.getString("asset"), rs.getBigDecimal("amount"),
                rs.getDate("value_date").toLocalDate());
        t.setId(rs.getLong("transfer_id"));
        t.setStatus(Transfer.Status.valueOf(rs.getString("status")));
        return t;
    }
}
