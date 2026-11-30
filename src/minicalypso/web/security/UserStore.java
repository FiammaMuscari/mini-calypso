package minicalypso.web.security;

import java.io.PrintStream;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Usuarios del dashboard, con sus roles y el bloqueo por intentos fallidos.
 *
 * Las claves no estan en el codigo: se leen de variables de entorno
 * (MC_PASS_OPERADOR, MC_PASS_BACKOFFICE, MC_PASS_SUPERVISORA, MC_PASS_ADMIN)
 * o, si no estan, se generan al azar al arrancar y se muestran una sola vez
 * en la consola.
 */
public final class UserStore {
    public static final int MIN_PASSWORD = 12;
    public static final int MAX_FAILS = 5;
    public static final Duration LOCK_TIME = Duration.ofMinutes(5);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final class User {
        public final String name;
        public final Set<Role> roles;
        private final byte[] salt;
        private final byte[] hash;

        private User(String name, Set<Role> roles, byte[] salt, byte[] hash) {
            this.name = name;
            this.roles = Collections.unmodifiableSet(roles);
            this.salt = salt;
            this.hash = hash;
        }
    }

    private static final class Attempts {
        int fails;
        Instant lockedUntil = Instant.EPOCH;
    }

    private final Map<String, User> users = new ConcurrentHashMap<>();
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final byte[] dummySalt = PasswordHasher.newSalt();
    private final byte[] dummyHash = PasswordHasher.hash("clave-que-no-existe".toCharArray(), dummySalt);
    private final Clock clock;

    public UserStore(Clock clock) {
        this.clock = clock;
    }

    public void add(String name, char[] password, Role role) {
        if (!name.matches("[a-z]{3,20}")) {
            throw new IllegalArgumentException("Nombre de usuario invalido");
        }
        if (password.length < MIN_PASSWORD) {
            throw new IllegalArgumentException("La clave debe tener al menos " + MIN_PASSWORD + " caracteres");
        }
        byte[] salt = PasswordHasher.newSalt();
        users.put(name, new User(name, EnumSet.of(role), salt, PasswordHasher.hash(password, salt)));
    }

    /**
     * Devuelve el usuario si la clave es correcta. Para un usuario inexistente
     * tambien calcula un hash, asi la respuesta tarda lo mismo y no se puede
     * adivinar que usuarios existen.
     */
    public Optional<User> authenticate(String name, char[] password) {
        User u = name == null ? null : users.get(name);
        if (u == null) {
            PasswordHasher.matches(password, dummySalt, dummyHash);
            return Optional.empty();
        }
        Attempts a = attempts.computeIfAbsent(u.name, k -> new Attempts());
        synchronized (a) {
            Instant now = clock.instant();
            if (now.isBefore(a.lockedUntil)) {
                return Optional.empty();
            }
            if (PasswordHasher.matches(password, u.salt, u.hash)) {
                a.fails = 0;
                return Optional.of(u);
            }
            a.fails++;
            if (a.fails >= MAX_FAILS) {
                a.fails = 0;
                a.lockedUntil = now.plus(LOCK_TIME);
            }
            return Optional.empty();
        }
    }

    public boolean isLocked(String name) {
        Attempts a = attempts.get(name);
        if (a == null) {
            return false;
        }
        synchronized (a) {
            return clock.instant().isBefore(a.lockedUntil);
        }
    }

    /** Los cuatro usuarios de la demo, uno por rol. */
    public static UserStore withDemoUsers(Map<String, String> env, PrintStream out) {
        UserStore store = new UserStore(Clock.systemUTC());
        String[][] defs = {
                {"operador", "OPERADOR"}, {"backoffice", "BACKOFFICE"},
                {"supervisora", "SUPERVISOR"}, {"admin", "ADMIN"}};
        for (String[] d : defs) {
            String fromEnv = env.get("MC_PASS_" + d[0].toUpperCase(Locale.ROOT));
            char[] pw;
            if (fromEnv != null && fromEnv.length() >= MIN_PASSWORD) {
                pw = fromEnv.toCharArray();
                out.println("  " + d[0] + "  (" + d[1] + ")  clave tomada de MC_PASS_" + d[0].toUpperCase(Locale.ROOT));
            } else {
                pw = randomPassword(16);
                out.println("  " + d[0] + " / " + new String(pw) + "  (" + d[1] + ")");
            }
            store.add(d[0], pw, Role.valueOf(d[1]));
            Arrays.fill(pw, '\0');
        }
        return store;
    }

    static char[] randomPassword(int length) {
        char[] pw = new char[length];
        for (int i = 0; i < length; i++) {
            pw[i] = ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length()));
        }
        return pw;
    }
}
