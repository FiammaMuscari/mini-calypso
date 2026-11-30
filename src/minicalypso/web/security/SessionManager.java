package minicalypso.web.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sesiones en memoria. El id de sesion y el token CSRF son 32 bytes al azar.
 * Una sesion vence a los 15 minutos sin uso o a las 8 horas, lo que pase primero.
 */
public final class SessionManager {
    public static final Duration IDLE = Duration.ofMinutes(15);
    public static final Duration ABSOLUTE = Duration.ofHours(8);
    public static final int MAX_SESSIONS = 100;
    private static final SecureRandom RANDOM = new SecureRandom();

    public static final class Session {
        public final String id;
        public final String csrf;
        public final UserStore.User user;
        private final Instant created;
        private volatile Instant lastSeen;
        /** Mensaje del ultimo POST, solo para esta sesion. */
        public volatile String flash = "";

        private Session(String id, String csrf, UserStore.User user, Instant now) {
            this.id = id;
            this.csrf = csrf;
            this.user = user;
            this.created = now;
            this.lastSeen = now;
        }
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Clock clock;

    public SessionManager(Clock clock) {
        this.clock = clock;
    }

    /** Siempre crea un id nuevo al iniciar sesion (evita la fijacion de sesion). */
    public Session create(UserStore.User user) {
        purgeExpired();
        while (sessions.size() >= MAX_SESSIONS) {
            sessions.values().stream().min(Comparator.comparing(s -> s.lastSeen))
                    .ifPresent(s -> sessions.remove(s.id));
        }
        Session s = new Session(token(), token(), user, clock.instant());
        sessions.put(s.id, s);
        return s;
    }

    public Optional<Session> get(String id) {
        if (id == null) {
            return Optional.empty();
        }
        Session s = sessions.get(id);
        if (s == null) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (expired(s, now)) {
            sessions.remove(id);
            return Optional.empty();
        }
        s.lastSeen = now;
        return Optional.of(s);
    }

    public void invalidate(String id) {
        if (id != null) {
            sessions.remove(id);
        }
    }

    private boolean expired(Session s, Instant now) {
        return now.isAfter(s.lastSeen.plus(IDLE)) || now.isAfter(s.created.plus(ABSOLUTE));
    }

    private void purgeExpired() {
        Instant now = clock.instant();
        sessions.values().removeIf(s -> expired(s, now));
    }

    public static String token() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** Comparacion de tiempo constante. */
    public static boolean sameToken(String expected, String given) {
        if (expected == null || given == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8));
    }
}
