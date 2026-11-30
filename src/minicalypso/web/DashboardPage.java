package minicalypso.web;

import minicalypso.app.Bootstrap;
import minicalypso.app.Operations;
import minicalypso.bo.BOMessage;
import minicalypso.bo.BOPosting;
import minicalypso.bo.BOTransfer;
import minicalypso.core.AppLog;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.marketdata.PricingEnv;
import minicalypso.refdata.LegalEntity;
import minicalypso.service.DSConnection;
import minicalypso.sme.SmeScenarios;
import minicalypso.web.security.AccessPolicy;
import minicalypso.web.security.Role;
import minicalypso.web.security.SessionManager;
import minicalypso.workflow.WorkflowEngine;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Arma el HTML del dashboard a partir del estado del DSConnection.
 * HTML renderizado en el servidor, sin frameworks: cada boton es un form POST.
 */
public final class DashboardPage {

    private DashboardPage() {}

    /** Token CSRF y roles del usuario que pide la pagina (null en el snapshot estatico). */
    private static final ThreadLocal<String> CSRF = new ThreadLocal<>();
    private static final ThreadLocal<Set<Role>> ROLES = new ThreadLocal<>();

    /** Dashboard para un usuario con sesion: cada form lleva su token CSRF. */
    public static String render(String flash, SessionManager.Session session) {
        CSRF.set(session.csrf);
        ROLES.set(session.user.roles);
        try {
            String html = render(false, flash);
            String bar = "<div class=\"userbar\">Usuario <b>" + esc(session.user.name) + "</b> · " + esc(session.user.roles.toString())
                    + "<form method=\"post\" action=\"/logout\"><input type=\"hidden\" name=\"csrf\" value=\"" + esc(session.csrf)
                    + "\"><button class=\"sm\">Cerrar sesion</button></form></div>";
            return html.replaceFirst("<body>", "<body>" + java.util.regex.Matcher.quoteReplacement(bar));
        } finally {
            CSRF.remove();
            ROLES.remove();
        }
    }

    public static String render(boolean snapshot, String flash) {
        DSConnection ds = DSConnection.getDefault();
        PricingEnv env = ds.getPricingEnv();
        LocalDate today = ds.getValDate();
        StringBuilder h = new StringBuilder(64_000);

        h.append("<!doctype html><html lang=\"es\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<title>mini-calypso · Book Pymes</title><style>").append(CSS).append("</style></head><body>");

        // ---------- Encabezado ----------
        h.append("<header><div><h1>mini-calypso <span>· Book Pymes</span></h1>")
                .append("<p class=\"sub\">Simulación educativa de un sistema de Capital Markets al estilo Calypso. ")
                .append("Banco, clientes y mercado <b>ficticios</b>.</p></div>")
                .append("<div class=\"date\"><small>Fecha valor</small><b>").append(today).append("</b></div></header>");

        if (snapshot) {
            h.append("<div class=\"banner\">Captura estática generada por GitHub Actions después de correr la demo completa ")
                    .append("(un mes de operaciones). Los botones están desactivados; para usarlo en vivo: <code>./run.ps1 --web</code></div>");
        }
        if (flash != null && !flash.isEmpty()) {
            h.append("<div class=\"flash\">").append(esc(flash).replace("\n", "<br>")).append("</div>");
        }

        // ---------- Barra de operaciones ----------
        h.append("<section class=\"toolbar\"><b>Cierre del día</b>");
        form(h, snapshot, "/eod", "EOD +1 día", "primary", "days", "1");
        form(h, snapshot, "/eod", "+7 días", "", "days", "7");
        form(h, snapshot, "/eod", "+30 días", "", "days", "30");
        h.append("<b>Mercado</b>");
        form(h, snapshot, "/shock", "Devaluación 10%", "warn", "pct", "10");
        form(h, snapshot, "/shock", "Apreciación 5%", "", "pct", "-5");
        h.append("<b>Operaciones</b>");
        form(h, snapshot, "/verify-pending", "Verificar pendientes", "");
        form(h, snapshot, "/confirm-all", "Clientes confirman", "");
        form(h, snapshot, "/demo", "Correr demo completa", "primary");
        form(h, snapshot, "/reset", "Reiniciar", "danger");
        h.append("</section>");

        h.append("<div class=\"grid2\">");

        // ---------- Mercado ----------
        h.append("<section><h2>Pricing Environment <small>").append(esc(env.getName())).append("</small></h2>")
                .append("<table><tr><th>Dato</th><th class=\"r\">Valor</th></tr>");
        h.append(row2("Spot USD/ARS", fmt(env.spot("USD", "ARS"))));
        for (int d : new int[]{30, 60, 90}) {
            h.append(row2("Forward USD/ARS " + d + " días", fmt(env.forward("USD", "ARS", today, today.plusDays(d)))));
        }
        for (String ccy : env.getCurrencies()) {
            h.append(row2("Tasa " + ccy, String.format("%.2f%%", env.getRate(ccy) * 100)));
        }
        h.append("</table><p class=\"hint\">Forward = spot × (1 + tasa ARS × t) / (1 + tasa USD × t). ")
                .append("Por eso el dólar a futuro es más caro que hoy.</p></section>");

        // ---------- Limites ----------
        h.append("<section><h2>Límites de crédito <small>USD</small></h2><table>")
                .append("<tr><th>Cliente</th><th class=\"r\">Límite</th><th class=\"r\">Uso</th><th>%</th></tr>");
        for (LegalEntity le : ds.getLegalEntities()) {
            double used = ds.exposureUsd(le.getCode());
            double pct = 100 * used / le.getCreditLimitUsd();
            String cls = pct > 90 ? "bar hot" : pct > 60 ? "bar mid" : "bar";
            h.append("<tr><td><b>").append(esc(le.getName())).append("</b><br><small>").append(esc(le.getCode()))
                    .append(" · ").append(esc(le.getSegment())).append("</small></td><td class=\"r\">")
                    .append(fmt0(le.getCreditLimitUsd())).append("</td><td class=\"r\">").append(fmt0(used))
                    .append("</td><td><div class=\"").append(cls).append("\"><i style=\"width:")
                    .append(String.format(java.util.Locale.ROOT, "%.0f", Math.min(100, pct))).append("%\"></i></div><small>")
                    .append(String.format("%.0f%%", pct)).append("</small></td></tr>");
        }
        h.append("</table><p class=\"hint\">Los plazos fijos no consumen límite: el deudor es el banco.</p></section>");
        h.append("</div>");

        // ---------- Escenarios ----------
        h.append("<section><h2>Soluciones para pymes <small>cada botón carga (NEW) y verifica (VERIFY) la operación</small></h2><div class=\"cards\">");
        for (SmeScenarios.Scenario s : SmeScenarios.all()) {
            h.append("<div class=\"card\"><h3>").append(esc(s.title)).append("</h3><p class=\"client\">")
                    .append(esc(s.client)).append("</p><p><b>Necesidad:</b> ").append(esc(s.need))
                    .append("</p><p><b>Solución:</b> ").append(esc(s.solution)).append("</p><p class=\"lesson\">")
                    .append(esc(s.lesson)).append("</p>");
            form(h, snapshot, "/scenario", "Ejecutar", "primary", "id", s.id);
            h.append("</div>");
        }
        h.append("</div></section>");

        // ---------- Trades ----------
        List<Trade> trades = ds.getTrades();
        WorkflowEngine wf = ds.getWorkflow();
        h.append("<section><h2>Trades <small>").append(trades.size()).append("</small></h2>");
        if (trades.isEmpty()) {
            h.append("<p class=\"empty\">Todavía no hay operaciones. Ejecutá un escenario o la demo completa.</p>");
        } else {
            h.append("<div class=\"scroll\"><table><tr><th>ID</th><th>Cliente</th><th>Producto</th><th>Detalle</th>")
                    .append("<th>Status</th><th>Keywords</th><th>Valuación</th><th>Acciones</th></tr>");
            for (Trade t : trades) {
                h.append("<tr><td>").append(t.getId()).append("</td><td>").append(esc(t.getCounterparty()))
                        .append("</td><td>").append(esc(t.getProduct().getType())).append("</td><td class=\"desc\">")
                        .append(esc(t.getProduct().describe())).append("</td><td>").append(badge(t.getStatus()))
                        .append("</td><td><small>").append(esc(keywords(t.getKeywords()))).append("</small></td><td><small>")
                        .append(measures(ds.getMeasures(t.getId()))).append("</small></td><td class=\"actions\">");
                for (String action : wf.availableActions(t.getStatus())) {
                    if (!Status.MATURE.equals(action)) {
                        form(h, snapshot, "/trade-action", action, Status.CANCEL.equals(action) ? "danger sm" : "sm",
                                "trade", String.valueOf(t.getId()), "action", action);
                    }
                }
                if (Status.PENDING.equals(t.getStatus())) {
                    double usd = ds.getPricingEnv().toUsd(t.getNotional(), t.getCurrency());
                    if (usd > Bootstrap.APPROVAL_THRESHOLD_USD && t.getKeyword("Approver") == null) {
                        form(h, snapshot, "/approve", "Aprobar (supervisor)", "warn sm", "trade", String.valueOf(t.getId()));
                    }
                    for (String ccy : t.getProduct().getCurrencies()) {
                        if (!ds.findSDI(t.getCounterparty(), ccy).isPresent()) {
                            form(h, snapshot, "/add-sdi", "Cargar SDI " + ccy, "warn sm",
                                    "cpty", t.getCounterparty(), "ccy", ccy);
                        }
                    }
                }
                h.append("</td></tr>");
            }
            h.append("</table></div>");
        }
        h.append("</section>");

        // ---------- Transfers ----------
        List<BOTransfer> transfers = ds.getAllTransfers();
        h.append("<section><h2>BOTransfers <small>").append(transfers.size()).append(" · lo que se paga y se cobra</small></h2>");
        if (transfers.isEmpty()) {
            h.append("<p class=\"empty\">Se generan cuando un trade queda VERIFIED.</p>");
        } else {
            h.append("<div class=\"scroll short\"><table><tr><th>ID</th><th>Trade</th><th>Cliente</th><th>Dir.</th><th>Tipo</th>")
                    .append("<th class=\"r\">Monto</th><th>Fecha valor</th><th>Vía</th><th>Status</th></tr>");
            for (BOTransfer x : transfers) {
                h.append("<tr><td>").append(x.getId()).append("</td><td>").append(x.getTradeId() == 0 ? "neto" : String.valueOf(x.getTradeId()))
                        .append("</td><td>").append(esc(x.getCounterparty())).append("</td><td>")
                        .append(BOTransfer.PAY.equals(x.getDirection()) ? "<span class=\"pay\">PAGA</span>" : "<span class=\"rec\">COBRA</span>")
                        .append("</td><td>").append(esc(x.getType())).append("</td><td class=\"r\">").append(esc(x.getCurrency()))
                        .append(" ").append(fmt(x.getAmount())).append("</td><td>").append(x.getValueDate()).append("</td><td><small>")
                        .append(esc(x.getMethod())).append("</small></td><td>").append(badge(x.getStatus()))
                        .append(x.getNettedIntoId() > 0 ? " <small>→ #" + x.getNettedIntoId() + "</small>" : "")
                        .append("</td></tr>");
            }
            h.append("</table></div>");
        }
        h.append("</section>");

        h.append("<div class=\"grid2\">");

        // ---------- Mensajes ----------
        List<BOMessage> messages = ds.getAllMessages();
        h.append("<section><h2>BOMessages <small>").append(messages.size()).append("</small></h2>");
        if (messages.isEmpty()) {
            h.append("<p class=\"empty\">Confirmaciones, cancelaciones y órdenes de pago.</p>");
        } else {
            h.append("<div class=\"scroll short\"><table><tr><th>ID</th><th>Tipo</th><th>Para</th><th>Status</th><th>Texto</th></tr>");
            for (BOMessage m : messages) {
                h.append("<tr><td>").append(m.getId()).append("</td><td>").append(esc(m.getType())).append("</td><td><small>")
                        .append(esc(m.getReceiver())).append("</small></td><td>").append(badge(m.getStatus()))
                        .append("</td><td class=\"desc\"><small>").append(esc(m.getBody())).append("</small></td></tr>");
            }
            h.append("</table></div>");
        }
        h.append("</section>");

        // ---------- Asientos ----------
        List<BOPosting> postings = ds.getPostings();
        h.append("<section><h2>Asientos contables <small>").append(postings.size()).append("</small></h2>");
        if (postings.isEmpty()) {
            h.append("<p class=\"empty\">Se generan cuando un transfer se liquida (SETTLED).</p>");
        } else {
            h.append("<div class=\"scroll short\"><table><tr><th>Fecha</th><th>Debe</th><th>Haber</th><th class=\"r\">Monto</th></tr>");
            for (BOPosting p : postings) {
                h.append("<tr><td>").append(p.getDate()).append("</td><td><small>").append(esc(p.getDebitAccount()))
                        .append("</small></td><td><small>").append(esc(p.getCreditAccount())).append("</small></td><td class=\"r\">")
                        .append(esc(p.getCurrency())).append(" ").append(fmt(p.getAmount())).append("</td></tr>");
            }
            h.append("</table></div>");
        }
        h.append("</section></div>");

        h.append("<div class=\"grid2\">");

        // ---------- Scheduled tasks y workflow ----------
        h.append("<section><h2>Scheduled Tasks</h2><ul class=\"tasks\">");
        List<String> descriptions = Operations.taskDescriptions();
        for (int i = 0; i < Operations.TASKS.size(); i++) {
            h.append("<li>");
            form(h, snapshot, "/task", Operations.TASKS.get(i), "sm", "name", Operations.TASKS.get(i));
            h.append(" <small>").append(esc(descriptions.get(i).substring(descriptions.get(i).indexOf(':') + 1))).append("</small></li>");
        }
        h.append("</ul><h2>Workflow de trades</h2><table><tr><th>Desde</th><th>Acción</th><th>Hasta</th><th>Reglas</th></tr>");
        for (WorkflowEngine.Transition tr : wf.getTransitions()) {
            h.append("<tr><td>").append(badge(tr.getFromStatus())).append("</td><td><code>").append(tr.getAction())
                    .append("</code></td><td>").append(badge(tr.getToStatus())).append("</td><td><small>")
                    .append(esc(String.join(", ", tr.getRuleNames()))).append("</small></td></tr>");
        }
        h.append("</table></section>");

        // ---------- Log ----------
        List<String> log = AppLog.lines();
        h.append("<section><h2>Log <small>últimas líneas primero</small></h2><pre class=\"log\">");
        for (int i = log.size() - 1, shown = 0; i >= 0 && shown < 200; i--, shown++) {
            h.append(esc(log.get(i))).append('\n');
        }
        h.append("</pre></section></div>");

        h.append("<footer>mini-calypso · proyecto de estudio, no afiliado a Calypso ni a Nasdaq. Todos los datos son ficticios.</footer>");
        h.append("</body></html>");
        return h.toString();
    }

    // ---------- helpers ----------

    private static void form(StringBuilder h, boolean disabled, String path, String label, String cls, String... kv) {
        Set<Role> roles = ROLES.get();
        boolean noPermission = roles != null && !AccessPolicy.allowed(path, roles);
        h.append("<form method=\"post\" action=\"").append(path).append("\">");
        String csrf = CSRF.get();
        if (csrf != null) {
            h.append("<input type=\"hidden\" name=\"csrf\" value=\"").append(esc(csrf)).append("\">");
        }
        for (int i = 0; i + 1 < kv.length; i += 2) {
            h.append("<input type=\"hidden\" name=\"").append(esc(kv[i])).append("\" value=\"").append(esc(kv[i + 1])).append("\">");
        }
        h.append("<button class=\"").append(cls).append("\"").append(disabled || noPermission ? " disabled" : "")
                .append(noPermission ? " title=\"Tu rol no tiene permiso\"" : "").append(">")
                .append(esc(label)).append("</button></form>");
    }

    private static String row2(String a, String b) {
        return "<tr><td>" + esc(a) + "</td><td class=\"r\">" + esc(b) + "</td></tr>";
    }

    private static String badge(String status) {
        return "<span class=\"b b-" + esc(status) + "\">" + esc(status) + "</span>";
    }

    private static String keywords(Map<String, String> kw) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : kw.entrySet()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private static String measures(Map<String, Double> m) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Double> e : m.entrySet()) {
            String cls = e.getKey().startsWith("NPV") ? (e.getValue() >= 0 ? " class=\"rec\"" : " class=\"pay\"") : "";
            sb.append(esc(e.getKey())).append(": <span").append(cls).append(">").append(fmt(e.getValue())).append("</span><br>");
        }
        return sb.toString();
    }

    private static String fmt(double x) {
        return String.format("%,.2f", x);
    }

    private static String fmt0(double x) {
        return String.format("%,.0f", x);
    }

    public static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static final String CSS =
            ":root{--bg:#f6f7f9;--card:#fff;--ink:#1d2330;--mut:#6b7385;--line:#e3e6ec;--acc:#2f5bd3;--ok:#1d8a5b;--bad:#c2410c;--warn:#b7791f}"
            + "*{box-sizing:border-box}body{margin:0;font:14px/1.45 system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:var(--bg);color:var(--ink);padding:20px 24px 40px}"
            + "header{display:flex;justify-content:space-between;align-items:flex-end;gap:16px;margin-bottom:14px}"
            + "h1{margin:0;font-size:22px}h1 span{color:var(--mut);font-weight:500}.sub{margin:4px 0 0;color:var(--mut)}"
            + ".date{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:8px 14px;text-align:right}.date small{display:block;color:var(--mut)}.date b{font-size:18px}"
            + "section{background:var(--card);border:1px solid var(--line);border-radius:12px;padding:14px 16px;margin-bottom:14px;min-width:0}"
            + "h2{font-size:15px;margin:0 0 10px}h2 small{color:var(--mut);font-weight:400;margin-left:6px}h3{font-size:14px;margin:0 0 2px}"
            + ".grid2{display:grid;grid-template-columns:1fr 1fr;gap:14px}.grid2>section{margin-bottom:0}.grid2{margin-bottom:14px}"
            + "@media(max-width:900px){.grid2{grid-template-columns:1fr}}"
            + ".toolbar{display:flex;flex-wrap:wrap;gap:6px;align-items:center}.toolbar b{margin:0 2px 0 10px;color:var(--mut);font-size:12px;text-transform:uppercase;letter-spacing:.04em}.toolbar b:first-child{margin-left:0}"
            + "form{display:inline}button{font:inherit;font-size:13px;border:1px solid var(--line);background:#fff;border-radius:7px;padding:5px 10px;cursor:pointer;margin:2px 2px 2px 0}"
            + "button:hover{border-color:var(--acc)}button.primary{background:var(--acc);border-color:var(--acc);color:#fff}button.warn{border-color:var(--warn);color:var(--warn)}"
            + "button.danger{border-color:var(--bad);color:var(--bad)}button.sm{font-size:12px;padding:2px 7px}button:disabled{opacity:.45;cursor:default}"
            + "table{width:100%;border-collapse:collapse}th,td{text-align:left;padding:5px 6px;border-bottom:1px solid var(--line);vertical-align:top}th{font-size:12px;color:var(--mut);font-weight:600;position:sticky;top:0;background:var(--card)}"
            + ".r{text-align:right;white-space:nowrap}.desc{max-width:360px}.actions{white-space:nowrap}.scroll{overflow:auto;max-height:520px}.scroll.short{max-height:340px}"
            + ".cards{display:grid;grid-template-columns:repeat(auto-fill,minmax(250px,1fr));gap:10px}.card{border:1px solid var(--line);border-radius:10px;padding:10px 12px}"
            + ".card p{margin:4px 0}.client{color:var(--mut);font-size:12px;font-family:ui-monospace,monospace}.lesson{color:#3b4a6b;background:#eef2fb;border-radius:6px;padding:5px 7px;font-size:12.5px}"
            + ".b{display:inline-block;font-size:11px;font-weight:600;padding:1px 7px;border-radius:99px;background:#eceff4;color:#475069}"
            + ".b-VERIFIED,.b-SETTLED,.b-ACK{background:#e3f4ec;color:var(--ok)}.b-CONFIRMED{background:#dfe8fb;color:var(--acc)}.b-PENDING{background:#fdf1dc;color:var(--warn)}"
            + ".b-CANCELED{background:#fde7df;color:var(--bad)}.b-MATURED,.b-NETTED{background:#eee;color:#666}.b-SENT{background:#e8e3fb;color:#5b3fc4}"
            + ".pay{color:var(--bad);font-weight:600}.rec{color:var(--ok);font-weight:600}"
            + ".bar{height:8px;background:#eceff4;border-radius:99px;overflow:hidden;width:90px;display:inline-block;vertical-align:middle;margin-right:6px}.bar i{display:block;height:100%;background:var(--ok)}.bar.mid i{background:var(--warn)}.bar.hot i{background:var(--bad)}"
            + ".hint{color:var(--mut);font-size:12.5px;margin:8px 0 0}.empty{color:var(--mut);margin:0}"
            + ".banner{background:#fff7e6;border:1px solid #f3d89b;border-radius:10px;padding:9px 13px;margin-bottom:14px}"
            + ".flash{background:#eef5ff;border:1px solid #bcd3fb;border-radius:10px;padding:9px 13px;margin-bottom:14px;font-family:ui-monospace,monospace;font-size:12.5px}"
            + ".tasks{list-style:none;padding:0;margin:0 0 14px}.tasks li{margin:3px 0}"
            + ".log{background:#141a26;color:#cfd6e4;border-radius:8px;padding:10px;font-size:11.5px;max-height:470px;overflow:auto;white-space:pre-wrap;margin:0}"
            + ".userbar{display:flex;justify-content:flex-end;align-items:center;gap:8px;font-size:12.5px;color:var(--mut);margin:-8px 0 10px}"
            + "code{background:#eef0f4;border-radius:4px;padding:0 4px}footer{color:var(--mut);font-size:12px;text-align:center;margin-top:10px}";
}
