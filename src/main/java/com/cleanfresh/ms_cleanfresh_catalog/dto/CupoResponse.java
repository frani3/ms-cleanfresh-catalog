package com.cleanfresh.ms_cleanfresh_catalog.dto;

/** Cupos que quedan de un servicio en una sucursal tras reservar o devolver. */
public record CupoResponse(String servicio, String sucursal, int cupos) {
}
