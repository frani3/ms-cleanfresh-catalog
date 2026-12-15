package com.cleanfresh.ms_cleanfresh_catalog.dto;

import java.util.Map;

/** {@code cupos} (Spec 048) es el stock disponible por sucursal; el resto del contrato es el de EP1. */
public record ServiceResponse(
        Long id,
        String nombre,
        String descripcion,
        Double precio,
        Double duracionHoras,
        Boolean disponible,
        Map<String, Boolean> sucursales,
        Map<String, Integer> cupos
) {
}
