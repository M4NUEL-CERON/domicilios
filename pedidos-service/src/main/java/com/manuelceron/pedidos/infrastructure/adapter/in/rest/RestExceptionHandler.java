package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.ProductoNoEncontradoException;
import com.manuelceron.pedidos.domain.exception.AccionNoPermitidaException;
import com.manuelceron.pedidos.domain.exception.ProductoNoDisponibleException;
import com.manuelceron.pedidos.domain.exception.TransicionEstadoInvalidaException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;

/**
 * Every error leaves as RFC 9457 problem details (application/problem+json).
 * The parent class already does it for Spring's own errors: invalid body, failed @Valid, bad parameters.
 */
@RestControllerAdvice
class RestExceptionHandler extends ResponseEntityExceptionHandler {

    /** Adds which fields failed, e.g. {"campo": "items[0].cantidad", "mensaje": "..."}. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ex.getBody();
        problem.setDetail("La solicitud tiene campos inválidos");
        problem.setProperty("errores", ex.getBindingResult().getFieldErrors().stream()
                .map(f -> Map.of("campo", f.getField(), "mensaje", String.valueOf(f.getDefaultMessage())))
                .toList());
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler({PedidoNoEncontradoException.class, ProductoNoEncontradoException.class})
    ProblemDetail noEncontrado(RuntimeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    // the request is well formed but cannot be served as it is: 422, not 400
    @ExceptionHandler(ProductoNoDisponibleException.class)
    ProblemDetail productoNoDisponible(ProductoNoDisponibleException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    @ExceptionHandler(AccionNoPermitidaException.class)
    ProblemDetail accionNoPermitida(AccionNoPermitidaException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(TransicionEstadoInvalidaException.class)
    ProblemDetail transicionInvalida(TransicionEstadoInvalidaException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail cambioConcurrente() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "El pedido cambió mientras se actualizaba; consúltalo de nuevo e intenta otra vez");
    }
}
