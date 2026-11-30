package minicalypso.core.extension;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * Configuracion tipo "domain values": que reglas corre cada transicion, que
 * reglas contables y que tareas estan activas, y sus atributos.
 *
 * Se lee primero domainvalues-core.properties (valores del producto) y despues
 * domainvalues.properties (los del banco), que pisa lo que repita.
 */
public final class DomainValues {
    public static final String CORE_FILE = "domainvalues-core.properties";
    public static final String BANK_FILE = "domainvalues.properties";

    private final Properties props;

    private DomainValues(Properties props) {
        this.props = props;
    }

    public static DomainValues load() {
        Properties p = new Properties();
        read(p, CORE_FILE, true);
        read(p, BANK_FILE, false);
        return new DomainValues(p);
    }

    public static DomainValues of(Map<String, String> values) {
        Properties p = new Properties();
        p.putAll(values);
        return new DomainValues(p);
    }

    /** Copia con un valor cambiado (util en tests y para parametros de una corrida). */
    public DomainValues with(String key, String value) {
        Properties p = new Properties();
        p.putAll(props);
        p.setProperty(key, value);
        return new DomainValues(p);
    }

    public String get(String key) {
        String v = props.getProperty(key);
        return v == null ? null : v.trim();
    }

    public String get(String key, String defaultValue) {
        String v = get(key);
        return v == null || v.isEmpty() ? defaultValue : v;
    }

    /** Lista separada por comas, sin espacios ni vacios. */
    public List<String> list(String key) {
        String v = get(key);
        if (v == null || v.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>();
        for (String part : v.split(",")) {
            if (!part.isBlank()) {
                out.add(part.trim());
            }
        }
        return out;
    }

    /** Todos los valores que empiezan con un prefijo, sin el prefijo. */
    public Map<String, String> withPrefix(String prefix) {
        Map<String, String> out = new TreeMap<>();
        for (String key : props.stringPropertyNames()) {
            if (key.startsWith(prefix)) {
                out.put(key.substring(prefix.length()), get(key));
            }
        }
        return out;
    }

    private static void read(Properties into, String resource, boolean required) {
        try (InputStream in = DomainValues.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                if (required) {
                    throw new ExtensionException("Falta el archivo de configuracion " + resource);
                }
                return;
            }
            into.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new ExtensionException("No se pudo leer " + resource, e);
        }
    }
}
