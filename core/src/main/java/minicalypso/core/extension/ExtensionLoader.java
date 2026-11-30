package minicalypso.core.extension;

import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * El mecanismo de extension, hecho a mano con reflexion.
 *
 * Para un nombre logico (por ejemplo "CheckLimit") y un area (WORKFLOW):
 *   1. busca la clase del banco:     customx.workflow.CheckLimitRule
 *   2. si no existe, usa la del core: minicalypso.core.workflow.rules.CheckLimitRule
 *   3. si tampoco existe, falla con un mensaje claro.
 *
 * Asi el banco cambia el comportamiento agregando una clase con el nombre
 * correcto, sin tocar el core. Los nombres vienen de la configuracion y se
 * validan: solo letras y numeros, nunca un nombre de clase completo, para que
 * la configuracion no pueda cargar cualquier clase del classpath.
 */
public final class ExtensionLoader {
    public static final String CUSTOM_ROOT = "customx";
    public static final String CORE_ROOT = "minicalypso.core";

    private final ClassLoader classLoader;
    private final Map<String, String> resolutions = new LinkedHashMap<>();

    public ExtensionLoader() {
        this(ExtensionLoader.class.getClassLoader());
    }

    public ExtensionLoader(ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    /** Crea una instancia nueva de la extension (custom si existe, si no la del core). */
    public <T> T newInstance(Area area, String name, Class<T> type) {
        Class<? extends T> impl = resolve(area, name, type);
        try {
            return impl.getDeclaredConstructor().newInstance();
        } catch (NoSuchMethodException e) {
            throw new ExtensionException(impl.getName() + " necesita un constructor publico sin parametros", e);
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new ExtensionException("No se pudo crear " + impl.getName(), e);
        }
    }

    /** Busca la clase que implementa la extension, sin instanciarla. */
    public <T> Class<? extends T> resolve(Area area, String name, Class<T> type) {
        validateName(name);
        for (String candidate : List.of(area.customClassName(name), area.coreClassName(name))) {
            Class<?> found = load(candidate);
            if (found == null) {
                continue;
            }
            if (!type.isAssignableFrom(found)) {
                throw new ExtensionException(candidate + " no implementa " + type.getSimpleName());
            }
            synchronized (resolutions) {
                resolutions.put(area + ":" + name, found.getName());
            }
            return found.asSubclass(type);
        }
        throw new ExtensionException("No hay implementacion para " + area + " '" + name + "'. Se busco "
                + area.customClassName(name) + " y " + area.coreClassName(name));
    }

    /** Que clase quedo resolviendo cada extension (sirve para soporte y para la demo). */
    public Map<String, String> resolutions() {
        synchronized (resolutions) {
            return new LinkedHashMap<>(resolutions);
        }
    }

    static void validateName(String name) {
        if (name == null || !name.matches("[A-Z][A-Za-z0-9]{0,59}")) {
            throw new ExtensionException("Nombre de extension invalido: debe ser una palabra en CamelCase");
        }
    }

    private Class<?> load(String className) {
        try {
            return Class.forName(className, true, classLoader);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
}
