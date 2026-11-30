package minicalypso.core.persistence;

import minicalypso.core.bo.Posting;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

/** Persistencia de asientos (tabla bo_posting). */
public final class PostingDao {
    private static final String COLUMNS = "posting_id, trade_id, transfer_id, event_id, event_type, posting_date,"
            + " debit_account, credit_account, currency, amount, rule_name, reversal_of";

    /** Saldo de una cuenta en una moneda: debe menos haber. */
    public record AccountBalance(String account, String currency, BigDecimal debit, BigDecimal credit) {
        public BigDecimal balance() {
            return debit.subtract(credit);
        }
    }

    private final Database db;

    public PostingDao(Database db) {
        this.db = db;
    }

    public Posting save(Posting p) {
        p.setId(db.nextValue("seq_posting"));
        db.update("INSERT INTO bo_posting (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", ps -> {
            ps.setLong(1, p.getId());
            ps.setLong(2, p.getTradeId());
            if (p.getTransferId() == null) {
                ps.setNull(3, Types.BIGINT);
            } else {
                ps.setLong(3, p.getTransferId());
            }
            ps.setLong(4, p.getEventId());
            ps.setString(5, p.getEventType());
            ps.setDate(6, Date.valueOf(p.getDate()));
            ps.setString(7, p.getDebitAccount());
            ps.setString(8, p.getCreditAccount());
            ps.setString(9, p.getCurrency());
            ps.setBigDecimal(10, p.getAmount());
            ps.setString(11, p.getRuleName());
            if (p.getReversalOf() == null) {
                ps.setNull(12, Types.BIGINT);
            } else {
                ps.setLong(12, p.getReversalOf());
            }
        });
        return p;
    }

    public List<Posting> findByTrade(long tradeId) {
        return db.query("SELECT " + COLUMNS + " FROM bo_posting WHERE trade_id = ? ORDER BY posting_id",
                ps -> ps.setLong(1, tradeId), PostingDao::map);
    }

    public List<Posting> findAll() {
        return db.query("SELECT " + COLUMNS + " FROM bo_posting ORDER BY posting_id", PostingDao::map);
    }

    /** Balance de sumas y saldos por cuenta y moneda. */
    public List<AccountBalance> trialBalance() {
        return db.query("SELECT account, currency, SUM(debit) AS debit, SUM(credit) AS credit FROM ("
                        + " SELECT debit_account AS account, currency, amount AS debit, 0 AS credit FROM bo_posting"
                        + " UNION ALL"
                        + " SELECT credit_account, currency, 0, amount FROM bo_posting"
                        + ") m GROUP BY account, currency ORDER BY currency, account",
                rs -> new AccountBalance(rs.getString("account"), rs.getString("currency"),
                        rs.getBigDecimal("debit"), rs.getBigDecimal("credit")));
    }

    private static Posting map(ResultSet rs) throws SQLException {
        long transferId = rs.getLong("transfer_id");
        Posting p = new Posting(rs.getLong("trade_id"), rs.wasNull() ? null : transferId,
                rs.getDate("posting_date").toLocalDate(), rs.getString("debit_account"),
                rs.getString("credit_account"), rs.getString("currency"), rs.getBigDecimal("amount"));
        p.setId(rs.getLong("posting_id"));
        p.setEventId(rs.getLong("event_id"));
        p.setEventType(rs.getString("event_type"));
        p.setRuleName(rs.getString("rule_name"));
        long reversalOf = rs.getLong("reversal_of");
        p.setReversalOf(rs.wasNull() ? null : reversalOf);
        return p;
    }
}
