package pe.edu.upc.educacionparatodos.integrations;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class WikipediaClientTest {

    private final WikipediaClient cliente = new WikipediaClient("http://localhost:1", "Prueba/1.0", 1);

    @Test
    @DisplayName("Lee titulo, resumen, imagen y enlace del articulo")
    void leeElArticulo() {
        String json = """
                {"type":"standard","title":"Fracción","extract":"Una fracción representa partes de un todo.",
                 "thumbnail":{"source":"https://upload.wikimedia.org/f.png"},
                 "content_urls":{"desktop":{"page":"https://es.wikipedia.org/wiki/Fracci%C3%B3n"}}}
                """;

        Optional<WikipediaClient.Articulo> articulo = cliente.leerResumen(json);

        assertThat(articulo).isPresent();
        assertThat(articulo.get().titulo()).isEqualTo("Fracción");
        assertThat(articulo.get().resumen()).startsWith("Una fracción");
        assertThat(articulo.get().imagen()).endsWith("f.png");
        assertThat(articulo.get().url()).contains("es.wikipedia.org");
    }

    @Test
    @DisplayName("Ignora las paginas de desambiguacion")
    void ignoraDesambiguacion() {
        String json = """
                {"type":"disambiguation","title":"Lectura","extract":"Lectura puede referirse a:"}
                """;

        assertThat(cliente.leerResumen(json)).isEmpty();
    }

    @Test
    @DisplayName("Recorta los resumenes muy largos en el final de una oracion")
    void recortaResumenesLargos() {
        String oracion = "Esta es una oracion de prueba bastante larga. ";
        String json = "{\"type\":\"standard\",\"title\":\"X\",\"extract\":\"" + oracion.repeat(40) + "\"}";

        String resumen = cliente.leerResumen(json).orElseThrow().resumen();

        assertThat(resumen.length()).isLessThanOrEqualTo(700);
        assertThat(resumen).endsWith(".");
    }

    @Test
    @DisplayName("Lee los titulos que devuelve el buscador de Wikipedia")
    void leeLosTitulosDeLaBusqueda() {
        String json = """
                {"pages":[{"id":1,"title":"Cuerpo humano"},{"id":2,"title":""},{"id":3,"title":"Anatomía humana"}]}
                """;

        assertThat(cliente.leerTitulos(json)).containsExactly("Cuerpo humano", "Anatomía humana");
    }
}
