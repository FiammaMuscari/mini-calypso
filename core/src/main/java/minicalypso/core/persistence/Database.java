package minicalypso.core.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la base con JDBC simple (sin frameworks). Todas las consultas usan
 * PreparedStatement con parametros: nunca se concatena un dato en el SQL.
 */
public final class Database {

    @FunctionalInterface
    public interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private static final Binder NO_PARAMS = ps -> { };

    private final String url;

    public Database(String url) {
        this.url = url;
    }

    public Connection connection() {
        try {
            return DriverManager.getConnection(url, "sa", "");
        } catch (SQLException e) {
            throw new DataAccessException("No se pudo conectar a la base", e);
        }
    }

    public int update(String sql, Binder binder) {
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.bind(ps);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Fallo: " + sql, e);
        }
    }

    public <T> List<T> query(String sql, Binder binder, RowMapper<T> mapper) {
        try (Connection c = connection(); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Fallo: " + sql, e);
        }
    }

    public <T> List<T> query(String sql, RowMapper<T> mapper) {
        return query(sql, NO_PARAMS, mapper);
    }

    public <T> Optional<T> queryOne(String sql, Binder binder, RowMapper<T> mapper) {
        List<T> rows = query(sql, binder, mapper);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    /** Proximo valor de una secuencia. El nombre no viene del usuario: solo constantes del codigo. */
    public long nextValue(String sequence) {
        if (!sequence.matches("seq_[a-z_]+")) {
            throw new IllegalArgumentException("Secuencia invalida");
        }
        return queryOne("SELECT NEXT VALUE FOR " + sequence, NO_PARAMS, rs -> rs.getLong(1))
                .orElseThrow(() -> new DataAccessException("Secuencia sin valor"));
    }

    /**
     * Corre un script SQL del classpath (sentencias separadas por ';').
     * Si no es obligatorio y no existe, no hace nada.
     */
    public void runScript(String resource, boolean required) {
        String script;
        try (InputStream in = Database.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                if (required) {
                    throw new DataAccessException("No se encontro el script " + resource);
                }
                return;
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("No se pudo leer " + resource, e);
        }
        StringBuilder clean = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                clean.append(line).append('\n');
            }
        }
        try (Connection c = connection(); Statement st = c.createStatement()) {
            for (String sql : clean.toString().split(";")) {
                if (!sql.isBlank()) {
                    st.execute(sql);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Fallo el script " + resource, e);
        }
    }

    public void shutdown() {
        try (Connection c = connection(); Statement st = c.createStatement()) {
            st.execute("SHUTDOWN");
        } catch (SQLException e) {
            throw new DataAccessException("No se pudo cerrar la base", e);
        }
    }
}
