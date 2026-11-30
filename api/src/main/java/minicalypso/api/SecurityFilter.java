package minicalypso.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Protecciones de una demo publica (datos ficticios, sin login):
 *  - headers de seguridad en todas las respuestas (CSP estricta, sin iframes, nosniff);
 *  - los POST solo aceptan JSON del mismo origen (bloquea formularios de otros sitios);
 *  - limite de tamano del pedido;
 *  - limite de pedidos por IP y por minuto (mas estricto para escrituras).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityFilter extends OncePerRequestFilter {
    static final int MAX_BODY_BYTES = 8 * 1024;
    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private record Window(long minute, int reads, int writes) {}

    private final int readsPerMinute;
    private final int writesPerMinute;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public SecurityFilter(@Value("${minicalypso.rate.reads-per-minute:240}") int readsPerMinute,
                          @Value("${minicalypso.rate.writes-per-minute:40}") int writesPerMinute) {
        this.readsPerMinute = readsPerMinute;
        this.writesPerMinute = writesPerMinute;
        this.clock = Clock.systemUTC();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        res.setHeader("Content-Security-Policy", "default-src 'self'; script-src 'self'; style-src 'self'; "
                + "img-src 'self' data:; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; "
                + "form-action 'none'; object-src 'none'");
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("X-Frame-Options", "DENY");
        res.setHeader("Referrer-Policy", "no-referrer");
        res.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        res.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");

        if (req.isSecure() || "https".equalsIgnoreCase(req.getHeader("X-Forwarded-Proto"))) {
            // una vez que el navegador la vio por HTTPS, nunca vuelve a usar HTTP
            res.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }

        boolean api = req.getRequestURI().startsWith("/api/");
        if (api) {
            res.setHeader("Cache-Control", "no-store");
        }
        boolean write = "POST".equals(req.getMethod());

        if (write) {
            if (req.getContentLengthLong() > MAX_BODY_BYTES) {
                reject(res, 413, "Pedido demasiado grande");
                return;
            }
            String type = req.getContentType();
            if (type == null || !type.toLowerCase().startsWith("application/json")) {
                reject(res, 415, "Se espera JSON");
                return;
            }
            String origin = req.getHeader("Origin");
            if (origin != null && !origin.equals(ownOrigin(req))) {
                reject(res, 403, "Origen no permitido");
                return;
            }
        }
        if (api && !allow(clientId(req), write)) {
            res.setHeader("Retry-After", "60");
            reject(res, 429, "Demasiados pedidos. Proba de nuevo en un minuto.");
            return;
        }
        chain.doFilter(req, res);
    }

    private boolean allow(String client, boolean write) {
        long minute = clock.millis() / 60_000;
        if (windows.size() > MAX_TRACKED_CLIENTS) {
            windows.entrySet().removeIf(e -> e.getValue().minute() < minute);
        }
        Window w = windows.compute(client, (k, old) -> {
            Window base = old == null || old.minute() != minute ? new Window(minute, 0, 0) : old;
            return write ? new Window(minute, base.reads(), base.writes() + 1) : new Window(minute, base.reads() + 1, base.writes());
        });
        return write ? w.writes() <= writesPerMinute : w.reads() <= readsPerMinute;
    }

    /**
     * IP del cliente. Detras del proxy de Render se usa la ULTIMA de
     * X-Forwarded-For: la agrega el proxy. Las anteriores las puede escribir
     * el propio cliente, asi que usarlas permitiria saltear el limite
     * inventando una IP distinta en cada pedido.
     */
    static String clientId(HttpServletRequest req) {
        String fwd = req.getHeader("X-Forwarded-For");
        if (fwd != null && !fwd.isBlank()) {
            String[] parts = fwd.split(",");
            String last = parts[parts.length - 1].trim();
            if (!last.isEmpty()) {
                return last.length() > 64 ? last.substring(0, 64) : last;
            }
        }
        return req.getRemoteAddr();
    }

    private static String ownOrigin(HttpServletRequest req) {
        String proto = req.getHeader("X-Forwarded-Proto");
        String scheme = proto != null ? proto : req.getScheme();
        int port = req.getServerPort();
        boolean defaultPort = ("https".equals(scheme) && (port == 443 || proto != null))
                || ("http".equals(scheme) && port == 80);
        return scheme + "://" + req.getServerName() + (defaultPort ? "" : ":" + port);
    }

    private static void reject(HttpServletResponse res, int status, String detail) throws IOException {
        res.setStatus(status);
        res.setContentType("application/problem+json");
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + detail + "\"}");
    }
}
