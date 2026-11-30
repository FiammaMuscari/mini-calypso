package minicalypso.web.security;

import java.util.Collection;

/**
 * Dato de entrada invalido. El mensaje es seguro para mostrarle al usuario:
 * nunca incluye el valor que mando.
 */
public final class BadRequest extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public BadRequest(String message) {
        super(message);
    }

    public static long tradeId(String v) {
        if (v == null || !v.matches("\\d{1,12}")) {
            throw new BadRequest("Numero de trade invalido");
        }
        return Long.parseLong(v);
    }

    public static int intInRange(String v, int min, int max, String what) {
        if (v == null || !v.matches("-?\\d{1,4}")) {
            throw new BadRequest(what + ": tiene que ser un numero entero");
        }
        int n = Integer.parseInt(v);
        if (n < min || n > max) {
            throw new BadRequest(what + ": tiene que estar entre " + min + " y " + max);
        }
        return n;
    }

    public static String oneOf(String v, Collection<String> allowed, String what) {
        if (v == null || !allowed.contains(v)) {
            throw new BadRequest(what + ": valor no permitido");
        }
        return v;
    }

    public static String currency(String v) {
        if (v == null || !v.matches("[A-Z]{3}")) {
            throw new BadRequest("Moneda invalida");
        }
        return v;
    }
}
