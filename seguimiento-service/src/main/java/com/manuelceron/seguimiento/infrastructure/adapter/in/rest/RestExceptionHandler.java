package com.manuelceron.seguimiento.infrastructure.adapter.in.rest;

import com.manuelceron.seguimiento.application.AccesoAlPedidoDenegadoException;
import com.manuelceron.seguimiento.application.PedidoNoEncontradoException;
import com.manuelceron.seguimiento.application.PedidosNoDisponibleException;
import com.manuelceron.seguimiento.domain.exception.CoordenadasInvalidasException;
import com.manuelceron.seguimiento.domain.exception.PedidoNoEnCaminoException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.reactive.result.method.annotation.ResponseEntityExceptionHandler;

/** Every error leaves as RFC 9457 problem details, like in pedidos-service. */
@RestControllerAdvice
class RestExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(PedidoNoEncontradoException.class)
    ProblemDetail noEncontrado(PedidoNoEncontradoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(AccesoAlPedidoDenegadoException.class)
    ProblemDetail denegado(AccesoAlPedidoDenegadoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(PedidoNoEnCaminoException.class)
    ProblemDetail noEnCamino(PedidoNoEnCaminoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(CoordenadasInvalidasException.class)
    ProblemDetail coordenadas(CoordenadasInvalidasException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    @ExceptionHandler(PedidosNoDisponibleException.class)
    ProblemDetail pedidosCaido(PedidosNoDisponibleException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }
}
