package pe.edu.upc.educacionparatodos.controllers;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EjercicioControllerTest {

    @Test
    @DisplayName("Quita la explicacion (revela la respuesta) y conserva las alternativas")
    void quitaLaExplicacion() {
        String json = "{\"alternativas\":[\"18\",\"23\"],\"explicacion\":\"38 - 15 = 23\"}";

        String resultado = EjercicioController.sinExplicacion(json);

        assertThat(resultado).doesNotContain("explicacion").contains("alternativas").contains("23");
    }

    @Test
    @DisplayName("Si el contenido no es JSON o no tiene explicacion lo deja igual")
    void dejaIgualOtrosContenidos() {
        assertThat(EjercicioController.sinExplicacion(null)).isNull();
        assertThat(EjercicioController.sinExplicacion("texto libre")).isEqualTo("texto libre");
        assertThat(EjercicioController.sinExplicacion("{\"alternativas\":[\"a\"]}")).isEqualTo("{\"alternativas\":[\"a\"]}");
    }
}
