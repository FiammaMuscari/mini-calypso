package minicalypso.api;

import minicalypso.trading.InvalidInputException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.NoSuchElementException;

/**
 * Errores de la API en formato estandar (RFC 9457). Nunca devuelven detalles
 * internos ni repiten lo que mando el cliente. Los errores de permisos los
 * resuelve Spring Security (401/403).
 */
@RestControllerAdvice(assignableTypes = TradeApiController.class)
public class ApiErrors {

    @ExceptionHandler(InvalidInputException.class)
    public ProblemDetail invalid(InvalidInputException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ProblemDetail badParameter() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Parametro invalido o faltante");
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail notFound() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "No existe");
    }
}
