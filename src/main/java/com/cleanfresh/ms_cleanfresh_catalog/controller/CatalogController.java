package com.cleanfresh.ms_cleanfresh_catalog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.cleanfresh.ms_cleanfresh_catalog.dto.CupoRequest;
import com.cleanfresh.ms_cleanfresh_catalog.dto.CupoResponse;
import com.cleanfresh.ms_cleanfresh_catalog.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_catalog.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_catalog.dto.StockRequest;
import com.cleanfresh.ms_cleanfresh_catalog.service.CatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/catalog")
@Tag(name = "Catálogo", description = "Servicios de lavandería, su disponibilidad y su stock (cupos) por sucursal. Solo lo consultan el BFF y orders.")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @Operation(summary = "Lista todos los servicios del catálogo")
    @GetMapping
    public List<ServiceResponse> obtenerTodos() {
        return catalogService.obtenerTodos();
    }

    @Operation(summary = "Obtiene un servicio por su id (404 si no existe)")
    @GetMapping("/{id}")
    public ResponseEntity<ServiceResponse> obtenerPorId(@PathVariable Long id) {
        return catalogService.obtenerPorId(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Lista los servicios disponibles al menos en una sucursal")
    @GetMapping("/disponibles")
    public List<ServiceResponse> obtenerDisponibles() {
        return catalogService.obtenerDisponibles();
    }

    @Operation(summary = "Crea un servicio (400 si faltan datos o son inválidos, 409 si el nombre ya existe)")
    @PostMapping
    public ResponseEntity<ServiceResponse> crear(@RequestBody ServiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.crear(request));
    }

    @Operation(summary = "Edita un servicio completo (400 inválido, 404 no existe, 409 nombre repetido)")
    @PutMapping("/{id}")
    public ServiceResponse actualizar(@PathVariable Long id, @RequestBody ServiceRequest request) {
        return catalogService.actualizar(id, request);
    }

    @Operation(summary = "Elimina un servicio (404 si no existe)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        catalogService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Fija los cupos de un servicio en una sucursal (400 si es negativo, 404 si no existe el servicio o la sucursal)")
    @PutMapping("/{id}/stock")
    public ServiceResponse fijarCupos(@PathVariable Long id, @RequestBody StockRequest request) {
        return catalogService.fijarCupos(id, request);
    }

    @Operation(summary = "Descuenta 1 cupo al aceptar una orden, de forma atómica (404 si no existe el servicio o la sucursal, 409 si no quedan cupos). Lo llama orders")
    @PostMapping("/cupos/reservar")
    public CupoResponse reservar(@RequestBody CupoRequest request) {
        return catalogService.reservar(request);
    }

    @Operation(summary = "Devuelve 1 cupo al cancelar una orden que ya lo había descontado. Lo llama orders")
    @PostMapping("/cupos/liberar")
    public CupoResponse liberar(@RequestBody CupoRequest request) {
        return catalogService.liberar(request);
    }
}
