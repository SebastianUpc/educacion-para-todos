package pe.edu.upc.educacionparatodos.integrations;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pe.edu.upc.educacionparatodos.exceptions.IaServiceException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GroqClientTest {

    private GroqClient cliente(String key) {
        return new GroqClient(key, "llama-3.3-70b-versatile", "http://localhost:1", 1);
    }

    @Test
    @DisplayName("Sin GROQ_API_KEY no intenta llamar a la API")
    void sinKey() {
        GroqClient groq = cliente("");

        assertThat(groq.estaConfigurado()).isFalse();
        assertThatThrownBy(() -> groq.generarTips(5)).isInstanceOf(IaServiceException.class);
    }

    @Test
    @DisplayName("Lee los tips del JSON de Groq, quita vacios y repetidos")
    void leeLosTips() {
        String respuesta = """
                {"choices":[{"message":{"content":"{\\"tips\\":[\\"Repasa cada dia\\",\\"  \\",\\"Repasa cada dia\\",\\"Duerme bien\\"]}"}}]}
                """;

        List<String> tips = cliente("key").extraerTips(respuesta);

        assertThat(tips).containsExactly("Repasa cada dia", "Duerme bien");
    }

    @Test
    @DisplayName("Si la respuesta no trae tips lanza un error controlado")
    void respuestaSinTips() {
        String respuesta = """
                {"choices":[{"message":{"content":"{\\"tips\\":[]}"}}]}
                """;

        assertThatThrownBy(() -> cliente("key").extraerTips(respuesta))
                .isInstanceOf(IaServiceException.class);
    }
}
