package pe.edu.upc.educacionparatodos.servicesimplements;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pe.edu.upc.educacionparatodos.dtos.ResumenTemaDTO;
import pe.edu.upc.educacionparatodos.entities.Tema;
import pe.edu.upc.educacionparatodos.integrations.WikipediaClient;
import pe.edu.upc.educacionparatodos.servicesinterfaces.ITemaService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumenTemaServiceImplementTest {

    private ITemaService temaService;
    private WikipediaClient wikipedia;
    private ResumenTemaServiceImplement service;

    @BeforeEach
    void setUp() {
        temaService = mock(ITemaService.class);
        wikipedia = mock(WikipediaClient.class);
        Clock reloj = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);
        service = new ResumenTemaServiceImplement(temaService, wikipedia, Duration.ofHours(24), reloj);

        Tema tema = new Tema("Matemática", "Fracciones");
        tema.setId(5L);
        when(temaService.findById(5L)).thenReturn(tema);
    }

    @Test
    @DisplayName("Devuelve el resumen de Wikipedia y lo reutiliza desde la cache")
    void usaLaCache() {
        when(wikipedia.buscarResumen("Fracciones")).thenReturn(Optional.of(new WikipediaClient.Articulo(
                "Fracción", "Una fracción representa partes de un todo.", null, "https://es.wikipedia.org/wiki/Fracción")));

        ResumenTemaDTO primero = service.obtenerResumen(5L);
        ResumenTemaDTO segundo = service.obtenerResumen(5L);

        assertThat(primero.isEncontrado()).isTrue();
        assertThat(primero.getTitulo()).isEqualTo("Fracción");
        assertThat(segundo.getResumen()).startsWith("Una fracción");
        verify(wikipedia, times(1)).buscarResumen(anyString());
    }

    @Test
    @DisplayName("Si Wikipedia no tiene el articulo responde encontrado = false sin error")
    void sinArticulo() {
        when(wikipedia.buscarResumen("Fracciones")).thenReturn(Optional.empty());

        ResumenTemaDTO dto = service.obtenerResumen(5L);

        assertThat(dto.isEncontrado()).isFalse();
        assertThat(dto.getTema()).isEqualTo("Fracciones");
    }
}
