package pe.edu.upc.educacionparatodos.servicesimplements;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import pe.edu.upc.educacionparatodos.dtos.TipsAcademicosDTO;
import pe.edu.upc.educacionparatodos.exceptions.IaServiceException;
import pe.edu.upc.educacionparatodos.integrations.GroqClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TipAcademicoServiceImplementTest {

    // Reloj que se puede adelantar a mano para probar la cache
    private static class RelojManual extends Clock {
        private Instant ahora = Instant.parse("2026-11-29T10:00:00Z");

        void avanzar(Duration d) {
            ahora = ahora.plus(d);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }

    private GroqClient groq;
    private RelojManual reloj;
    private TipAcademicoServiceImplement service;

    @BeforeEach
    void setUp() {
        groq = mock(GroqClient.class);
        reloj = new RelojManual();
        service = new TipAcademicoServiceImplement(groq, Duration.ofMinutes(60), reloj);
    }

    @Test
    @DisplayName("Usa los tips de Groq y no vuelve a llamar a la API mientras dura la cache")
    void usaLaCache() {
        when(groq.estaConfigurado()).thenReturn(true);
        when(groq.generarTips(anyInt())).thenReturn(List.of("Tip 1", "Tip 2"));

        TipsAcademicosDTO primero = service.obtenerTips();
        reloj.avanzar(Duration.ofMinutes(30));
        TipsAcademicosDTO segundo = service.obtenerTips();

        assertThat(primero.getFuente()).isEqualTo("GROQ");
        assertThat(segundo.getTips()).containsExactly("Tip 1", "Tip 2");
        verify(groq, times(1)).generarTips(anyInt());

        // Al vencer la cache se vuelve a pedir
        reloj.avanzar(Duration.ofMinutes(31));
        service.obtenerTips();
        verify(groq, times(2)).generarTips(anyInt());
    }

    @Test
    @DisplayName("Sin GROQ_API_KEY muestra los tips de respaldo sin llamar a Groq")
    void sinKeyUsaRespaldo() {
        when(groq.estaConfigurado()).thenReturn(false);

        TipsAcademicosDTO dto = service.obtenerTips();

        assertThat(dto.getFuente()).isEqualTo("RESPALDO");
        assertThat(dto.getTips()).isNotEmpty();
        verify(groq, never()).generarTips(anyInt());
    }

    @Test
    @DisplayName("Si Groq falla se mantienen los ultimos tips buenos")
    void siGroqFallaMantieneLosTips() {
        when(groq.estaConfigurado()).thenReturn(true);
        when(groq.generarTips(anyInt()))
                .thenReturn(List.of("Tip bueno"))
                .thenThrow(new IaServiceException(HttpStatus.GATEWAY_TIMEOUT, "sin conexion"));

        service.obtenerTips();
        reloj.avanzar(Duration.ofMinutes(61));
        TipsAcademicosDTO dto = service.obtenerTips();

        assertThat(dto.getFuente()).isEqualTo("GROQ");
        assertThat(dto.getTips()).containsExactly("Tip bueno");
    }
}
