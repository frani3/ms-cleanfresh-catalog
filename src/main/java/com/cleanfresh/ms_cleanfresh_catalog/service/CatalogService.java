package com.cleanfresh.ms_cleanfresh_catalog.service;

import com.cleanfresh.ms_cleanfresh_catalog.dto.CupoRequest;
import com.cleanfresh.ms_cleanfresh_catalog.dto.CupoResponse;
import com.cleanfresh.ms_cleanfresh_catalog.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_catalog.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_catalog.dto.StockRequest;
import com.cleanfresh.ms_cleanfresh_catalog.entity.ServiceEntity;
import com.cleanfresh.ms_cleanfresh_catalog.repository.ServiceJpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    /** Cupos con que nace un servicio en una sucursal habilitada si no se indican (Spec 048). */
    public static final int CUPOS_POR_DEFECTO = 20;

    private final ServiceJpaRepository repository;

    public CatalogService(ServiceJpaRepository repository) {
        this.repository = repository;
    }

    public List<ServiceResponse> obtenerTodos() {
        return repository.findAllByOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    public Optional<ServiceResponse> obtenerPorId(Long id) {
        return repository.findById(id).map(this::toResponse);
    }

    public List<ServiceResponse> obtenerDisponibles() {
        return repository.findByDisponibleTrueOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    // ---- CRUD de servicios (Spec 050) ----

    @Transactional
    public ServiceResponse crear(ServiceRequest request) {
        validar(request);
        if (repository.existsByNombreIgnoreCase(request.nombre().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un servicio llamado " + request.nombre().trim());
        }
        ServiceEntity nuevo = new ServiceEntity(request.nombre().trim(), request.descripcion(), request.precio(),
                request.duracionHoras(), disponible(request), request.sucursales(),
                cuposFinales(request.sucursales(), request.cupos(), Map.of()));
        return toResponse(repository.save(nuevo));
    }

    @Transactional
    public ServiceResponse actualizar(Long id, ServiceRequest request) {
        ServiceEntity servicio = buscar(id);
        validar(request);
        String nombre = request.nombre().trim();
        if (!nombre.equalsIgnoreCase(servicio.getNombre()) && repository.existsByNombreIgnoreCase(nombre)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un servicio llamado " + nombre);
        }
        Map<String, Integer> cupos = cuposFinales(request.sucursales(), request.cupos(), servicio.getCupos());
        servicio.setNombre(nombre);
        servicio.setDescripcion(request.descripcion());
        servicio.setPrecio(request.precio());
        servicio.setDuracionHoras(request.duracionHoras());
        servicio.setDisponible(disponible(request));
        servicio.getSucursales().clear();
        servicio.getSucursales().putAll(request.sucursales());
        servicio.getCupos().clear();
        servicio.getCupos().putAll(cupos);
        return toResponse(servicio);
    }

    @Transactional
    public void eliminar(Long id) {
        repository.delete(buscar(id));
    }

    // ---- Stock (Spec 048) ----

    /** El Admin fija los cupos de un servicio en una sucursal. */
    @Transactional
    public ServiceResponse fijarCupos(Long id, StockRequest request) {
        ServiceEntity servicio = buscar(id);
        if (request == null || request.sucursal() == null || request.sucursal().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta la sucursal");
        }
        if (request.cupos() == null || request.cupos() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los cupos deben ser un número igual o mayor que 0");
        }
        if (!servicio.getSucursales().containsKey(request.sucursal())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El servicio no tiene la sucursal " + request.sucursal());
        }
        servicio.getCupos().put(request.sucursal(), request.cupos());
        return toResponse(servicio);
    }

    /**
     * Descuenta 1 cupo al aceptar una orden. 404 si el servicio o la sucursal no existen y 409 si no quedan cupos
     * (el descuento es atómico: ver {@link ServiceJpaRepository#reservarCupo}).
     */
    @Transactional
    public CupoResponse reservar(CupoRequest request) {
        ServiceEntity servicio = servicioDe(request);
        if (repository.reservarCupo(servicio.getId(), request.sucursal()) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Sin cupos de " + servicio.getNombre() + " en " + request.sucursal());
        }
        return restantes(servicio.getId(), servicio.getNombre(), request.sucursal());
    }

    /** Devuelve 1 cupo (al cancelar una orden que ya lo había descontado). */
    @Transactional
    public CupoResponse liberar(CupoRequest request) {
        ServiceEntity servicio = servicioDe(request);
        repository.devolverCupo(servicio.getId(), request.sucursal());
        return restantes(servicio.getId(), servicio.getNombre(), request.sucursal());
    }

    private ServiceEntity servicioDe(CupoRequest request) {
        if (request == null || request.servicio() == null || request.servicio().isBlank()
                || request.sucursal() == null || request.sucursal().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faltan el servicio o la sucursal");
        }
        ServiceEntity servicio = repository.findByNombreIgnoreCase(request.servicio().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe el servicio " + request.servicio()));
        if (!servicio.getCupos().containsKey(request.sucursal())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "El servicio " + servicio.getNombre() + " no tiene cupos en " + request.sucursal());
        }
        return servicio;
    }

    private CupoResponse restantes(Long id, String nombre, String sucursal) {
        int cupos = repository.findById(id).map(s -> s.getCupos().getOrDefault(sucursal, 0)).orElse(0);
        return new CupoResponse(nombre, sucursal, cupos);
    }

    // ---- utilidades ----

    private ServiceEntity buscar(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el servicio " + id));
    }

    private static boolean disponible(ServiceRequest request) {
        return request.disponible() == null || request.disponible();
    }

    private static void validar(ServiceRequest request) {
        if (request == null || request.nombre() == null || request.nombre().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre es obligatorio");
        }
        if (request.precio() == null || request.precio() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El precio debe ser un número igual o mayor que 0");
        }
        if (request.duracionHoras() == null || request.duracionHoras() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La duración debe ser mayor que 0");
        }
        if (request.sucursales() == null || request.sucursales().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hay que indicar al menos una sucursal");
        }
        if (request.cupos() != null && request.cupos().values().stream().anyMatch(c -> c == null || c < 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los cupos deben ser números iguales o mayores que 0");
        }
    }

    /** Un valor de cupos por cada sucursal del servicio: el pedido, si no el que ya tenía, si no el valor por defecto. */
    static Map<String, Integer> cuposFinales(Map<String, Boolean> sucursales, Map<String, Integer> pedidos,
                                             Map<String, Integer> existentes) {
        Map<String, Integer> resultado = new LinkedHashMap<>();
        sucursales.forEach((sucursal, habilitada) -> {
            Integer valor = pedidos != null ? pedidos.get(sucursal) : null;
            if (valor == null) {
                valor = existentes.get(sucursal);
            }
            if (valor == null) {
                valor = Boolean.TRUE.equals(habilitada) ? CUPOS_POR_DEFECTO : 0;
            }
            resultado.put(sucursal, valor);
        });
        return resultado;
    }

    private ServiceResponse toResponse(ServiceEntity servicio) {
        return new ServiceResponse(
                servicio.getId(),
                servicio.getNombre(),
                servicio.getDescripcion(),
                servicio.getPrecio(),
                servicio.getDuracionHoras(),
                servicio.getDisponible(),
                Map.copyOf(servicio.getSucursales()),
                Map.copyOf(servicio.getCupos())
        );
    }
}
