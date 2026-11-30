package minicalypso.persistence;

import minicalypso.bo.BOMessage;
import minicalypso.bo.BOPosting;
import minicalypso.bo.BOTransfer;
import minicalypso.core.Trade;
import minicalypso.refdata.LegalEntity;
import minicalypso.refdata.SDI;
import minicalypso.service.DSConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Escribe en la base el estado del DSConnection despues de cada operacion.
 * Es como el Data Server de Calypso: los engines trabajan en memoria y la
 * base queda como registro consultable por SQL (reportes, auditoria, soporte).
 * Todo en una transaccion: o se guarda completo o no se guarda nada.
 */
@Repository
public class DomainStore {
    private final JdbcTemplate jdbc;

    public DomainStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void sync(DSConnection ds) {
        jdbc.update("DELETE FROM bo_posting");
        jdbc.update("DELETE FROM bo_message");
        jdbc.update("DELETE FROM bo_transfer");
        jdbc.update("DELETE FROM trade");
        jdbc.update("DELETE FROM sdi");
        jdbc.update("DELETE FROM legal_entity");

        List<Object[]> rows = new ArrayList<>();
        for (LegalEntity le : ds.getLegalEntities()) {
            rows.add(new Object[]{le.getCode(), le.getName(), le.getSegment(), money(le.getCreditLimitUsd())});
        }
        batch("INSERT INTO legal_entity (code, name, segment, credit_limit_usd) VALUES (?, ?, ?, ?)", rows);

        rows = new ArrayList<>();
        for (SDI s : ds.getSDIs()) {
            rows.add(new Object[]{s.getCounterparty(), s.getCurrency(), s.getMethod(), s.getAccount()});
        }
        batch("INSERT INTO sdi (counterparty, currency, method, account) VALUES (?, ?, ?, ?)", rows);

        rows = new ArrayList<>();
        for (Trade t : ds.getTrades()) {
            rows.add(new Object[]{t.getId(), t.getProduct().getType(), t.getCounterparty(), t.getBook(), t.getCurrency(),
                    money(t.getNotional()), date(t.getTradeDate()), date(t.getProduct().getMaturityDate()), t.getStatus(),
                    t.getKeyword("EnteredBy"), t.getKeyword("Approver"), cut(t.getProduct().describe(), 300)});
        }
        batch("INSERT INTO trade (trade_id, product_type, counterparty, book, currency, notional, trade_date, maturity_date,"
                + " status, entered_by, approver, description) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", rows);

        rows = new ArrayList<>();
        for (BOTransfer x : ds.getAllTransfers()) {
            rows.add(new Object[]{x.getId(), x.getTradeId(), x.getCounterparty(), x.getDirection(), x.getType(), x.getCurrency(),
                    money(x.getAmount()), date(x.getValueDate()), x.getMethod(), x.getStatus(),
                    x.getNettedIntoId() == 0 ? null : x.getNettedIntoId()});
        }
        batch("INSERT INTO bo_transfer (transfer_id, trade_id, counterparty, direction, transfer_type, currency, amount,"
                + " value_date, method, status, netted_into) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", rows);

        rows = new ArrayList<>();
        for (BOMessage m : ds.getAllMessages()) {
            rows.add(new Object[]{m.getId(), m.getTradeId(), m.getTransferId(), m.getType(), cut(m.getReceiver(), 80),
                    m.getStatus(), cut(m.getBody(), 2000)});
        }
        batch("INSERT INTO bo_message (message_id, trade_id, transfer_id, message_type, receiver, status, body)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", rows);

        rows = new ArrayList<>();
        for (BOPosting p : ds.getPostings()) {
            rows.add(new Object[]{p.getId(), p.getTransferId(), date(p.getDate()), p.getDebitAccount(), p.getCreditAccount(),
                    p.getCurrency(), money(p.getAmount()), cut(p.getDescription(), 200)});
        }
        batch("INSERT INTO bo_posting (posting_id, transfer_id, posting_date, debit_account, credit_account, currency,"
                + " amount, description) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", rows);
    }

    private void batch(String sql, List<Object[]> rows) {
        if (!rows.isEmpty()) {
            jdbc.batchUpdate(sql, rows);
        }
    }

    /** Importes con 2 decimales y redondeo bancario. */
    static BigDecimal money(double x) {
        return BigDecimal.valueOf(x).setScale(2, RoundingMode.HALF_EVEN);
    }

    private static Date date(LocalDate d) {
        return d == null ? null : Date.valueOf(d);
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
