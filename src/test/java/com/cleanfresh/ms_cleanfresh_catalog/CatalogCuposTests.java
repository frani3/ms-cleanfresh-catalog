package com.cleanfresh.ms_cleanfresh_catalog;

import com.cleanfresh.ms_cleanfresh_catalog.dto.CupoRequest;
import com.cleanfresh.ms_cleanfresh_catalog.dto.CupoResponse;
import com.cleanfresh.ms_cleanfresh_catalog.dto.ServiceRequest;
import com.cleanfresh.ms_cleanfresh_catalog.dto.ServiceResponse;
import com.cleanfresh.ms_cleanfresh_catalog.dto.StockRequest;
import com.cleanfresh.ms_cleanfresh_catalog.service.CatalogService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Specs 048 y 050: stock por sucursal y CRUD de servicios. Cada prueba crea y borra sus propios servicios. */
@SpringBootTest
class CatalogCuposTests {

    @Autowired
    private CatalogService catalogService;

    private final List<Long> creados = new ArrayList<>();

    @AfterEach
    void limpiar() {
        creados.forEach(id -> {
            try {
                catalogService.eliminar(id);
            } catch (ResponseStatusException ignorada) {
                // ya se había borrado dentro de la prueba
            }
        });
        creados.clear();
    }

    private ServiceResponse crearServicio(String nombre, int cuposProvidencia) {
        ServiceResponse creado = catalogService.crear(new ServiceRequest(nombre, "prueba", 1000.0, 1.0, true,
                Map.of("Providencia", true, "Maipú", false), Map.of("Providencia", cuposProvidencia)));
        creados.add(creado.id());
        return creado;
    }

    private static int status(ResponseStatusException e) {
        return e.getStatusCode().value();
    }

    @Test
    void lasSucursalesHabilitadasNacenConCuposPorDefectoYLasDeshabilitadasEnCero() {
        ServiceResponse secado = catalogService.obtenerPorId(1L).orElseThrow();
        ServiceResponse edredones = catalogService.obtenerPorId(4L).orElseThrow();

        assertEquals(CatalogService.CUPOS_POR_DEFECTO, secado.cupos().get("Providencia"));
        assertEquals(4, secado.cupos().size());
        assertEquals(CatalogService.CUPOS_POR_DEFECTO, edredones.cupos().get("Providencia"));
        assertEquals(0, edredones.cupos().get("Las Condes"));
    }

    @Test
    void reservarDescuentaUnCupoYLiberarLoDevuelve() {
        ServiceResponse servicio = crearServicio("Prueba reserva", 5);

        CupoResponse tras = catalogService.reservar(new CupoRequest("Prueba reserva", "Providencia"));
        assertEquals(4, tras.cupos());
        assertEquals(4, catalogService.obtenerPorId(servicio.id()).orElseThrow().cupos().get("Providencia"));

        CupoResponse devuelto = catalogService.liberar(new CupoRequest("Prueba reserva", "Providencia"));
        assertEquals(5, devuelto.cupos());
    }

    @Test
    void sinCuposNoSePuedeReservarYLaRespuestaEs409() {
        crearServicio("Prueba un cupo", 1);

        catalogService.reservar(new CupoRequest("Prueba un cupo", "Providencia"));
        ResponseStatusException sinCupos = assertThrows(ResponseStatusException.class,
                () -> catalogService.reservar(new CupoRequest("Prueba un cupo", "Providencia")));

        assertEquals(HttpStatus.CONFLICT.value(), status(sinCupos));
        assertTrue(sinCupos.getReason().contains("Sin cupos"));
    }

    @Test
    void elNombreDelServicioSeBuscaSinImportarMayusculas() {
        crearServicio("Prueba Mayusculas", 3);

        assertEquals(2, catalogService.reservar(new CupoRequest("prueba mayusculas", "Providencia")).cupos());
    }

    @Test
    void reservarUnServicioOUnaSucursalInexistenteEs404() {
        crearServicio("Prueba 404", 3);

        assertEquals(404, status(assertThrows(ResponseStatusException.class,
                () -> catalogService.reservar(new CupoRequest("No existe", "Providencia")))));
        assertEquals(404, status(assertThrows(ResponseStatusException.class,
                () -> catalogService.reservar(new CupoRequest("Prueba 404", "Antofagasta")))));
        assertEquals(400, status(assertThrows(ResponseStatusException.class,
                () -> catalogService.reservar(new CupoRequest(null, "Providencia")))));
    }

    @Test
    void elAdminFijaLosCuposYUnNegativoEs400() {
        ServiceResponse servicio = crearServicio("Prueba stock", 3);

        ServiceResponse editado = catalogService.fijarCupos(servicio.id(), new StockRequest("Providencia", 12));
        assertEquals(12, editado.cupos().get("Providencia"));

        assertEquals(400, status(assertThrows(ResponseStatusException.class,
                () -> catalogService.fijarCupos(servicio.id(), new StockRequest("Providencia", -1)))));
        assertEquals(404, status(assertThrows(ResponseStatusException.class,
                () -> catalogService.fijarCupos(servicio.id(), new StockRequest("Antofagasta", 1)))));
        assertEquals(404, status(assertThrows(ResponseStatusException.class,
                () -> catalogService.fijarCupos(99999L, new StockRequest("Providencia", 1)))));
    }

    @Test
    void crearUnServicioConNombreRepetidoEs409YConDatosInvalidosEs400() {
        crearServicio("Prueba duplicado", 2);

        ServiceRequest repetido = new ServiceRequest("PRUEBA DUPLICADO", "x", 1.0, 1.0, true, Map.of("Providencia", true), null);
        assertEquals(409, status(assertThrows(ResponseStatusException.class, () -> catalogService.crear(repetido))));

        assertEquals(400, status(assertThrows(ResponseStatusException.class, () -> catalogService.crear(
                new ServiceRequest(" ", "x", 1.0, 1.0, true, Map.of("Providencia", true), null)))));
        assertEquals(400, status(assertThrows(ResponseStatusException.class, () -> catalogService.crear(
                new ServiceRequest("Otro", "x", -5.0, 1.0, true, Map.of("Providencia", true), null)))));
        assertEquals(400, status(assertThrows(ResponseStatusException.class, () -> catalogService.crear(
                new ServiceRequest("Otro", "x", 5.0, 0.0, true, Map.of("Providencia", true), null)))));
        assertEquals(400, status(assertThrows(ResponseStatusException.class, () -> catalogService.crear(
                new ServiceRequest("Otro", "x", 5.0, 1.0, true, Map.of(), null)))));
    }

    @Test
    void editarCambiaLosDatosYConservaLosCuposDeLasSucursalesQueSeMantienen() {
        ServiceResponse servicio = crearServicio("Prueba edición", 7);

        ServiceResponse editado = catalogService.actualizar(servicio.id(), new ServiceRequest("Prueba edición 2", "nueva", 2500.0, 3.0,
                false, Map.of("Providencia", true, "Ñuñoa", true), null));

        assertEquals("Prueba edición 2", editado.nombre());
        assertEquals(2500.0, editado.precio());
        assertEquals(false, editado.disponible());
        assertEquals(7, editado.cupos().get("Providencia"));
        assertEquals(CatalogService.CUPOS_POR_DEFECTO, editado.cupos().get("Ñuñoa"));
        assertEquals(2, editado.cupos().size());
    }

    @Test
    void eliminarQuitaElServicioYUnSegundoIntentoEs404() {
        ServiceResponse servicio = crearServicio("Prueba borrar", 1);

        catalogService.eliminar(servicio.id());

        assertTrue(catalogService.obtenerPorId(servicio.id()).isEmpty());
        assertEquals(404, status(assertThrows(ResponseStatusException.class, () -> catalogService.eliminar(servicio.id()))));
    }
}
