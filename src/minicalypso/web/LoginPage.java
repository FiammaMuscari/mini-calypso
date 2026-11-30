package minicalypso.web;

/** Pantalla de ingreso. Sin scripts: la CSP del servidor no permite ninguno. */
final class LoginPage {
    private LoginPage() {}

    static String render(String error) {
        return "<!doctype html><html lang=\"es\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>mini-calypso · Ingreso</title><style>"
                + "body{margin:0;font:14px/1.45 system-ui,-apple-system,Segoe UI,Roboto,sans-serif;background:#f2f4f7;color:#15202c;"
                + "display:grid;place-items:center;min-height:100vh;padding:16px}"
                + "form{background:#fff;border:1px solid #d7dde5;border-radius:6px;padding:24px;width:min(340px,100%);display:flex;flex-direction:column;gap:10px}"
                + "h1{font-size:18px;margin:0 0 6px}label{font-size:12px;font-weight:600;color:#5a6676}"
                + "input{font:inherit;padding:8px 10px;border:1px solid #d7dde5;border-radius:4px}"
                + "button{font:inherit;font-weight:600;padding:9px;border:0;border-radius:4px;background:#1e4a7a;color:#fff;cursor:pointer}"
                + ".err{background:#fde7df;color:#ad3329;border-radius:4px;padding:8px 10px;font-size:13px}"
                + "small{color:#5a6676}</style></head><body>"
                + "<form method=\"post\" action=\"/login\" autocomplete=\"off\"><h1>mini-calypso · Book Pymes</h1>"
                + (error.isEmpty() ? "" : "<div class=\"err\">" + DashboardPage.esc(error) + "</div>")
                + "<label for=\"u\">Usuario</label><input id=\"u\" name=\"user\" required maxlength=\"20\" autocapitalize=\"none\">"
                + "<label for=\"p\">Clave</label><input id=\"p\" name=\"password\" type=\"password\" required maxlength=\"128\">"
                + "<button type=\"submit\">Ingresar</button>"
                + "<small>Las claves se muestran en la consola al iniciar el servidor.</small></form></body></html>";
    }
}
