package minicalypso.core.persistence;

import minicalypso.core.domain.Bond;
import minicalypso.core.domain.Book;
import minicalypso.core.domain.LegalEntity;

import java.util.List;
import java.util.Optional;

/** Datos de referencia: contrapartes, libros y bonos. */
public final class ReferenceDao {
    private final Database db;

    public ReferenceDao(Database db) {
        this.db = db;
    }

    public Optional<LegalEntity> findLegalEntity(String code) {
        return db.queryOne("SELECT code, name FROM legal_entity WHERE code = ?", ps -> ps.setString(1, code),
                rs -> new LegalEntity(rs.getString("code"), rs.getString("name")));
    }

    public List<LegalEntity> legalEntities() {
        return db.query("SELECT code, name FROM legal_entity ORDER BY code",
                rs -> new LegalEntity(rs.getString("code"), rs.getString("name")));
    }

    public Optional<Book> findBook(String name) {
        return db.queryOne("SELECT name, description FROM book WHERE name = ?", ps -> ps.setString(1, name),
                rs -> new Book(rs.getString("name"), rs.getString("description")));
    }

    public List<Book> books() {
        return db.query("SELECT name, description FROM book ORDER BY name",
                rs -> new Book(rs.getString("name"), rs.getString("description")));
    }

    public List<Bond> bonds() {
        return db.query("SELECT isin, issuer, currency, coupon_rate, maturity_date FROM bond ORDER BY isin",
                rs -> new Bond(rs.getString("isin"), rs.getString("issuer"), rs.getString("currency").trim(),
                        rs.getBigDecimal("coupon_rate"), rs.getDate("maturity_date").toLocalDate()));
    }

    public Optional<Bond> findBond(String isin) {
        return db.queryOne("SELECT isin, issuer, currency, coupon_rate, maturity_date FROM bond WHERE isin = ?",
                ps -> ps.setString(1, isin),
                rs -> new Bond(rs.getString("isin"), rs.getString("issuer"), rs.getString("currency").trim(),
                        rs.getBigDecimal("coupon_rate"), rs.getDate("maturity_date").toLocalDate()));
    }
}
