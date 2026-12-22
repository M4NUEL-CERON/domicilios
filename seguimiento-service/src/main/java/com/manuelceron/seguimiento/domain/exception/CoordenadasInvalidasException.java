package com.manuelceron.seguimiento.domain.exception;

public class CoordenadasInvalidasException extends RuntimeException {

    public CoordenadasInvalidasException(double latitud, double longitud) {
        super("Coordenadas fuera de rango: " + latitud + ", " + longitud);
    }
}
