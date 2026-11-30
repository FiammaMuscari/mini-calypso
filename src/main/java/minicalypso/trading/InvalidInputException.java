package minicalypso.trading;

import java.util.Collection;

/**
 * Dato de entrada invalido. El mensaje es seguro para mostrar:
 * nunca repite el valor que mando el usuario.
 */
public class InvalidInputException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public InvalidInputException(String message) {
        super(message);
    }

    public static int intInRange(Integer v, int min, int max, String what) {
        if (v == null || v < min || v > max) {
            throw new InvalidInputException(what + ": tiene que estar entre " + min + " y " + max);
        }
        return v;
    }

    public static String oneOf(String v, Collection<String> allowed, String what) {
        if (v == null || !allowed.contains(v)) {
            throw new InvalidInputException(what + ": valor no permitido");
        }
        return v;
    }

    public static String currency(String v) {
        if (v == null || !v.matches("[A-Z]{3}")) {
            throw new InvalidInputException("Moneda invalida");
        }
        return v;
    }
}
