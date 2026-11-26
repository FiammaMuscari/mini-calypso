package minicalypso.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import minicalypso.app.Bootstrap;
import minicalypso.app.DemoScript;
import minicalypso.app.Operations;
import minicalypso.sme.SmeScenarios;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Servidor web minimo con el HttpServer que trae el JDK (sin dependencias).
 *   GET  /            -> dashboard
 *   POST /scenario    -> ejecuta un escenario pyme
 *   POST /trade-action, /approve, /add-sdi, /task, /eod, /shock, ...
 * Despues de cada POST redirige a / (patron Post/Redirect/Get).
 */
public final class DashboardServer {
    private static final Object LOCK = new Object();
    private static String flash = "";

    private DashboardServer() {}

    public static void start(int port) throws IOException {
        Bootstrap.setup();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", DashboardServer::handle);
        server.start();
        System.out.println();
        System.out.println("  Dashboard listo en http://localhost:" + port + "  (Ctrl+C para cortar)");
        System.out.println();
    }

    private static void handle(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            if ("GET".equals(method) && "/".equals(path)) {
                String html;
                synchronized (LOCK) {
                    html = DashboardPage.render(false, flash);
                    flash = "";
                }
                send(ex, 200, html, "text/html; charset=utf-8");
            } else if ("POST".equals(method)) {
                Map<String, String> form = parseForm(readBody(ex.getRequestBody()));
                synchronized (LOCK) {
                    try {
                        flash = execute(path, form);
                    } catch (RuntimeException e) {
                        flash = "Error: " + e.getMessage();
                    }
                }
                ex.getResponseHeaders().set("Location", "/");
                ex.sendResponseHeaders(303, -1);
            } else {
                send(ex, 404, "No encontrado", "text/plain; charset=utf-8");
            }
        } finally {
            ex.close();
        }
    }

    static String execute(String path, Map<String, String> f) {
        switch (path) {
            case "/scenario":
                return String.join("\n", SmeScenarios.run(f.get("id")));
            case "/trade-action":
                return Operations.applyAction(Long.parseLong(f.get("trade")), f.get("action"));
            case "/approve":
                return Operations.approve(Long.parseLong(f.get("trade")), "supervisora.mesa");
            case "/add-sdi":
                return Operations.addSdi(f.get("cpty"), f.get("ccy"));
            case "/task":
                return Operations.runTask(f.get("name"));
            case "/eod":
                int days = Math.max(1, Math.min(90, Integer.parseInt(f.get("days"))));
                return Operations.endOfDay(days);
            case "/shock":
                return Operations.shockArs(Double.parseDouble(f.get("pct")));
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
                return "Ruta desconocida: " + path;
        }
    }

    private static String readBody(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static Map<String, String> parseForm(String body) throws IOException {
        Map<String, String> map = new HashMap<>();
        if (body == null || body.isEmpty()) {
            return map;
        }
        for (String pair : body.split("&")) {
            int i = pair.indexOf('=');
            String k = i < 0 ? pair : pair.substring(0, i);
            String v = i < 0 ? "" : pair.substring(i + 1);
            map.put(URLDecoder.decode(k, "UTF-8"), URLDecoder.decode(v, "UTF-8"));
        }
        return map;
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
