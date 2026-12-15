package com.cleanfresh.ms_cleanfresh_catalog.dto;

/** Reserva o devuelve 1 cupo de un servicio (por su nombre) en una sucursal; lo llama {@code orders} (Spec 048). */
public record CupoRequest(String servicio, String sucursal) {
}
