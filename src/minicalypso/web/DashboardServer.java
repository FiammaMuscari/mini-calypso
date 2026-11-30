package minicalypso.web;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import minicalypso.app.Bootstrap;
import minicalypso.app.DemoScript;
import minicalypso.app.Operations;
import minicalypso.core.AppLog;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.refdata.LegalEntity;
import minicalypso.service.DSConnection;
import minicalypso.sme.SmeScenarios;
import minicalypso.web.security.AccessPolicy;
import minicalypso.web.security.BadRequest;
import minicalypso.web.security.SessionManager;
import minicalypso.web.security.SessionManager.Session;
import minicalypso.web.security.UserStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Servidor web con el HttpServer del JDK (sin dependencias).
 *
 *   GET  /login, POST /login, POST /logout
 *   GET  /            dashboard (requiere sesion)
 *   POST /scenario, /trade-action, /approve, /add-sdi, /task, /eod, /shock, ...
 *
 * Seguridad:
 *  - Solo escucha en la interfaz local (127.0.0.1) y valida el header Host.
 *  - Login con usuario y clave (PBKDF2), bloqueo tras 5 intentos fallidos.
 *  - Sesion en cookie HttpOnly + SameSite=Strict, con vencimiento.
 *  - Token CSRF en cada POST y control del header Origin.
 *  - Permisos por rol en cada ruta (AccessPolicy) y control de cuatro ojos.
 *  - Validacion de cada dato de entrada; limite de tamano del body.
 *  - Headers de seguridad (CSP, X-Frame-Options, nosniff, no-store).
 *  - Auditoria: cada accion queda en el log con el usuario.
 *  - Errores internos: mensaje generico al usuario, detalle solo en el log.
 */
public final class DashboardServer {
    static final int MAX_BODY = 16 * 1024;
    static final String COOKIE = "mc_session";
    private static final Object LOCK = new Object();
    private static final Set<String> TRADE_ACTIONS = new HashSet<>(Arrays.asList(Status.VERIFY, Status.CONFIRM, Status.CANCEL));

    private final int port;
    private final UserStore users;
    private final SessionManager sessions;

    DashboardServer(int port, UserStore users, SessionManager sessions) {
        this.port = port;
        this.users = users;
        this.sessions = sessions;
    }

    public static void start(int port) throws IOException {
        if (port < 1024 || port > 65535) {
            throw new IllegalArgumentException("Puerto fuera de rango (1024-65535)");
        }
        Bootstrap.setup();
        System.out.println();
        System.out.println("  Usuarios de esta ejecucion (anotalos: las claves al azar no se vuelven a mostrar):");
        UserStore users = UserStore.withDemoUsers(System.getenv(), System.out);
        DashboardServer app = new DashboardServer(port, users, new SessionManager(Clock.systemUTC()));
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/", app::handle);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println();
        System.out.println("  Dashboard listo en http://localhost:" + port + "  (solo accesible desde esta computadora; Ctrl+C para cortar)");
        System.out.println();
    }

    private void handle(HttpExchange ex) throws IOException {
        try {
            securityHeaders(ex.getResponseHeaders());
            if (!hostAllowed(ex.getRequestHeaders().getFirst("Host"))) {
                send(ex, 400, "Host no permitido", "text/plain; charset=utf-8");
                return;
            }
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            boolean post = "POST".equals(method);
            if (!post && !"GET".equals(method)) {
                send(ex, 405, "Metodo no permitido", "text/plain; charset=utf-8");
                return;
            }
            if (post && !originAllowed(ex.getRequestHeaders())) {
                AppLog.log("Seguridad", "POST rechazado por Origin/Referer externo en " + safe(path));
                send(ex, 403, "Origen no permitido", "text/plain; charset=utf-8");
                return;
            }
            if ("/login".equals(path)) {
                if (post) {
                    login(ex);
                } else {
                    send(ex, 200, LoginPage.render(""), "text/html; charset=utf-8");
                }
                return;
            }

            Optional<Session> session = sessions.get(cookie(ex, COOKIE));
            if (!session.isPresent()) {
                redirect(ex, "/login");
                return;
            }
            Session s = session.get();
            if (!post) {
                if (!"/".equals(path)) {
                    send(ex, 404, "No encontrado", "text/plain; charset=utf-8");
                    return;
                }
                String html;
                synchronized (LOCK) {
                    html = DashboardPage.render(s.flash, s);
                }
                s.flash = "";
                send(ex, 200, html, "text/html; charset=utf-8");
                return;
            }

            Map<String, String> form = parseForm(ex);
            if (!SessionManager.sameToken(s.csrf, form.get("csrf"))) {
                AppLog.log("Seguridad", "Token CSRF invalido de " + s.user.name + " en " + safe(path));
                send(ex, 403, "Token de seguridad invalido. Volve a cargar la pagina.", "text/plain; charset=utf-8");
                return;
            }
            if ("/logout".equals(path)) {
                sessions.invalidate(s.id);
                AppLog.log("Auditoria", s.user.name + " cerro sesion");
                ex.getResponseHeaders().add("Set-Cookie", COOKIE + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
                redirect(ex, "/login");
                return;
            }
            if (!AccessPolicy.known(path)) {
                send(ex, 404, "No encontrado", "text/plain; charset=utf-8");
                return;
            }
            if (!AccessPolicy.allowed(path, s.user.roles)) {
                AppLog.log("Auditoria", "DENEGADO " + s.user.name + " " + path);
                s.flash = "Tu usuario (" + s.user.roles + ") no tiene permiso para esta accion.";
                redirect(ex, "/");
                return;
            }
            synchronized (LOCK) {
                try {
                    s.flash = execute(s.user.name, path, form);
                    AppLog.log("Auditoria", s.user.name + " " + path + " " + auditParams(form));
                } catch (BadRequest e) {
                    s.flash = "Dato invalido: " + e.getMessage();
                    AppLog.log("Auditoria", "RECHAZADO " + s.user.name + " " + path + ": " + e.getMessage());
                }
            }
            redirect(ex, "/");
        } catch (BodyTooLarge e) {
            send(ex, 413, "Pedido demasiado grande", "text/plain; charset=utf-8");
        } catch (BadRequest e) {
            send(ex, 400, e.getMessage(), "text/plain; charset=utf-8");
        } catch (RuntimeException e) {
            AppLog.log("Error", e.getClass().getSimpleName() + ": " + e.getMessage());
            send(ex, 500, "Error interno. El detalle quedo en el log.", "text/plain; charset=utf-8");
        } finally {
            ex.close();
        }
    }

    private void login(HttpExchange ex) throws IOException {
        Map<String, String> form = parseForm(ex);
        String user = form.getOrDefault("user", "");
        String pass = form.getOrDefault("password", "");
        if (!user.matches("[a-z]{3,20}") || pass.isEmpty() || pass.length() > 128) {
            send(ex, 401, LoginPage.render("Usuario o clave incorrectos."), "text/html; charset=utf-8");
            return;
        }
        char[] pw = pass.toCharArray();
        Optional<UserStore.User> u;
        try {
            u = users.authenticate(user, pw);
        } finally {
            Arrays.fill(pw, '\0');
        }
        if (!u.isPresent()) {
            AppLog.log("Seguridad", "Login fallido para '" + user + "'" + (users.isLocked(user) ? " (usuario bloqueado 5 min)" : ""));
            send(ex, 401, LoginPage.render("Usuario o clave incorrectos."), "text/html; charset=utf-8");
            return;
        }
        sessions.invalidate(cookie(ex, COOKIE));
        Session s = sessions.create(u.get());
        AppLog.log("Auditoria", user + " inicio sesion");
        ex.getResponseHeaders().add("Set-Cookie", COOKIE + "=" + s.id + "; Path=/; HttpOnly; SameSite=Strict");
        redirect(ex, "/");
    }

    /**
     * Ejecuta una accion ya autorizada. Valida cada dato: si algo no es lo
     * esperado, lanza BadRequest y no se toca el estado.
     */
    public static String execute(String user, String path, Map<String, String> f) {
        DSConnection ds = DSConnection.getDefault();
        switch (path) {
            case "/scenario": {
                String id = f.get("id");
                if (id == null || SmeScenarios.find(id) == null) {
                    throw new BadRequest("Escenario inexistente");
                }
                Set<Long> before = ds.getTrades().stream().map(Trade::getId).collect(Collectors.toSet());
                List<String> out = SmeScenarios.run(id);
                for (Trade t : ds.getTrades()) {
                    if (!before.contains(t.getId())) {
                        t.addKeyword(Operations.ENTERED_BY, user);
                    }
                }
                return String.join("\n", out);
            }
            case "/trade-action":
                return Operations.applyAction(BadRequest.tradeId(f.get("trade")),
                        BadRequest.oneOf(f.get("action"), TRADE_ACTIONS, "Accion"), user);
            case "/approve":
                return Operations.approve(BadRequest.tradeId(f.get("trade")), user);
            case "/add-sdi": {
                Set<String> codes = ds.getLegalEntities().stream().map(LegalEntity::getCode).collect(Collectors.toSet());
                return Operations.addSdi(BadRequest.oneOf(f.get("cpty"), codes, "Cliente"), BadRequest.currency(f.get("ccy")));
            }
            case "/task":
                return Operations.runTask(BadRequest.oneOf(f.get("name"), Operations.TASKS, "Tarea"));
            case "/eod":
                return Operations.endOfDay(BadRequest.intInRange(f.get("days"), 1, 90, "Dias"));
            case "/shock":
                return Operations.shockArs(BadRequest.intInRange(f.get("pct"), -50, 50, "Porcentaje"));
            case "/confirm-all":
                return Operations.confirmAll();
            case "/verify-pending":
                return Operations.verifyAllPending();
            case "/demo":
                DemoScript.runFull();
                return "Demo completa: 8 escenarios, rechazos resueltos, CSV importado, shock de devaluacion y 35 cierres diarios.";
            case "/reset":
                Bootstrap.setup();
                return "Ambiente reiniciado";
            default:
                throw new BadRequest("Ruta desconocida");
        }
    }

    // ---------- controles HTTP ----------

    private boolean hostAllowed(String host) {
        return host != null && (host.equals("localhost:" + port) || host.equals("127.0.0.1:" + port)
                || host.equals("[::1]:" + port));
    }

    /** Los navegadores mandan Origin en los POST: si viene de otro sitio, se rechaza. */
    private boolean originAllowed(Headers h) {
        String origin = h.getFirst("Origin");
        if (origin != null) {
            return isLocalOrigin(origin);
        }
        String referer = h.getFirst("Referer");
        return referer == null || isLocalOrigin(referer.replaceFirst("^(https?://[^/]+).*$", "$1"));
    }

    private boolean isLocalOrigin(String o) {
        return o.equals("http://localhost:" + port) || o.equals("http://127.0.0.1:" + port);
    }

    static void securityHeaders(Headers h) {
        h.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; img-src 'self' data:; "
                + "form-action 'self'; frame-ancestors 'none'; base-uri 'none'");
        h.set("X-Content-Type-Options", "nosniff");
        h.set("X-Frame-Options", "DENY");
        h.set("Referrer-Policy", "no-referrer");
        h.set("Cache-Control", "no-store");
        h.set("Cross-Origin-Opener-Policy", "same-origin");
        h.set("Cross-Origin-Resource-Policy", "same-origin");
    }

    private static String cookie(HttpExchange ex, String name) {
        List<String> all = ex.getRequestHeaders().get("Cookie");
        if (all == null) {
            return null;
        }
        for (String header : all) {
            for (String part : header.split(";")) {
                String p = part.trim();
                if (p.startsWith(name + "=")) {
                    return p.substring(name.length() + 1);
                }
            }
        }
        return null;
    }

    private static final class BodyTooLarge extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private static Map<String, String> parseForm(HttpExchange ex) throws IOException {
        String type = ex.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.toLowerCase().startsWith("application/x-www-form-urlencoded")) {
            throw new BadRequest("Formato de pedido no soportado");
        }
        String len = ex.getRequestHeaders().getFirst("Content-Length");
        if (len != null && len.matches("\\d{1,10}") && Long.parseLong(len) > MAX_BODY) {
            throw new BodyTooLarge();
        }
        String body = readBody(ex.getRequestBody());
        Map<String, String> map = new HashMap<>();
        if (body.isEmpty()) {
            return map;
        }
        String[] pairs = body.split("&");
        if (pairs.length > 20) {
            throw new BadRequest("Demasiados campos");
        }
        try {
            for (String pair : pairs) {
                int i = pair.indexOf('=');
                String k = URLDecoder.decode(i < 0 ? pair : pair.substring(0, i), "UTF-8");
                String v = URLDecoder.decode(i < 0 ? "" : pair.substring(i + 1), "UTF-8");
                map.putIfAbsent(k, v);
            }
        } catch (IllegalArgumentException e) {
            throw new BadRequest("Formulario mal codificado");
        }
        return map;
    }

    private static String readBody(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > MAX_BODY) {
                throw new BodyTooLarge();
            }
            out.write(buf, 0, n);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Para la auditoria: solo los campos conocidos, nunca el token CSRF. */
    private static String auditParams(Map<String, String> f) {
        StringBuilder sb = new StringBuilder();
        for (String k : new String[]{"id", "trade", "action", "cpty", "ccy", "name", "days", "pct"}) {
            if (f.containsKey(k)) {
                sb.append(k).append('=').append(safe(f.get(k))).append(' ');
            }
        }
        return sb.toString().trim();
    }

    /** Evita que un valor raro ensucie el log (saltos de linea, largo). */
    private static String safe(String s) {
        String clean = s == null ? "" : s.replaceAll("[^A-Za-z0-9_./-]", "?");
        return clean.length() > 40 ? clean.substring(0, 40) + "..." : clean;
    }

    private static void redirect(HttpExchange ex, String to) throws IOException {
        ex.getResponseHeaders().set("Location", to);
        ex.sendResponseHeaders(303, -1);
    }

    private static void send(HttpExchange ex, int code, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
