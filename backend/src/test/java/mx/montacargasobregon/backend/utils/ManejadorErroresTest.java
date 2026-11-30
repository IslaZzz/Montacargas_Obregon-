package mx.montacargasobregon.backend.utils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class ManejadorErroresTest {

    @Test
    void unArchivoDeMasDe10MbResponde400ConElMismoFormato() {
        ResponseEntity<Map<String, Object>> respuesta = new ManejadorErrores()
                .archivoPesado(new MaxUploadSizeExceededException(10L * 1024 * 1024));

        assertEquals(HttpStatus.BAD_REQUEST, respuesta.getStatusCode());
        assertEquals("Cada archivo puede pesar hasta 10 MB.", respuesta.getBody().get("mensaje"));
        assertEquals(Map.of(), respuesta.getBody().get("errores"));
    }
}