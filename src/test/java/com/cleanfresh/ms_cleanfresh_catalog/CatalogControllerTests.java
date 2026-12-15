package com.cleanfresh.ms_cleanfresh_catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Specs 048 y 050: los códigos HTTP de los endpoints nuevos del catálogo. */
@SpringBootTest
@AutoConfigureMockMvc
class CatalogControllerTests {

    @Autowired
    MockMvc mockMvc;

    private static final String SERVICIO = """
            {"nombre":"Prueba HTTP","descripcion":"x","precio":1000,"duracionHoras":1,"disponible":true,
             "sucursales":{"Providencia":true},"cupos":{"Providencia":2}}""";

    @Test
    void crearEditarYEliminarUnServicioPorHttp() throws Exception {
        MvcResult creado = mockMvc.perform(post("/api/catalog").contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cupos.Providencia").value(2))
                .andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(creado.getResponse().getContentAsString(), "$.id").toString();
        try {
            mockMvc.perform(post("/api/catalog").contentType(MediaType.APPLICATION_JSON).content(SERVICIO))
                    .andExpect(status().isConflict());

            mockMvc.perform(put("/api/catalog/" + id).contentType(MediaType.APPLICATION_JSON)
                            .content(SERVICIO.replace("\"precio\":1000", "\"precio\":2000")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.precio").value(2000.0));

            mockMvc.perform(put("/api/catalog/" + id + "/stock").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"sucursal\":\"Providencia\",\"cupos\":9}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cupos.Providencia").value(9));

            mockMvc.perform(put("/api/catalog/" + id + "/stock").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"sucursal\":\"Providencia\",\"cupos\":-4}"))
                    .andExpect(status().isBadRequest());
        } finally {
            mockMvc.perform(delete("/api/catalog/" + id)).andExpect(status().isNoContent());
        }
        mockMvc.perform(get("/api/catalog/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/catalog/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void reservarYLiberarResponden200404Y409() throws Exception {
        MvcResult creado = mockMvc.perform(post("/api/catalog").contentType(MediaType.APPLICATION_JSON)
                        .content(SERVICIO.replace("Prueba HTTP", "Prueba reserva HTTP").replace("\"Providencia\":2", "\"Providencia\":1")))
                .andExpect(status().isCreated()).andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(creado.getResponse().getContentAsString(), "$.id").toString();
        String cuerpo = "{\"servicio\":\"Prueba reserva HTTP\",\"sucursal\":\"Providencia\"}";
        try {
            mockMvc.perform(post("/api/catalog/cupos/reservar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cupos").value(0));
            mockMvc.perform(post("/api/catalog/cupos/reservar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Sin cupos de Prueba reserva HTTP en Providencia"));
            mockMvc.perform(post("/api/catalog/cupos/liberar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cupos").value(1));
            mockMvc.perform(post("/api/catalog/cupos/reservar").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"servicio\":\"No existe\",\"sucursal\":\"Providencia\"}"))
                    .andExpect(status().isNotFound());
        } finally {
            mockMvc.perform(delete("/api/catalog/" + id)).andExpect(status().isNoContent());
        }
    }
}
