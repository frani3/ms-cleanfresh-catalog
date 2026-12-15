package com.cleanfresh.ms_cleanfresh_catalog.dto;

import java.util.Map;

/** Cuerpo para crear o editar un servicio (Spec 050). {@code cupos} es opcional: sin él se usa el valor por defecto. */
public record ServiceRequest(
        String nombre,
        String descripcion,
        Double precio,
        Double duracionHoras,
        Boolean disponible,
        Map<String, Boolean> sucursales,
        Map<String, Integer> cupos
) {
}
