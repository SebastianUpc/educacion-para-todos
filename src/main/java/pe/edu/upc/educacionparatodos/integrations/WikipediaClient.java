package pe.edu.upc.educacionparatodos.integrations;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Tercera API externa: Wikipedia en espanol (resumen de cada tema).
// No necesita API key. Wikipedia exige identificar a la aplicacion con un
// User-Agent (con una URL de contacto) y limita las peticiones por cliente,
// por eso el servicio guarda los resumenes en cache.
// Solo se envia el nombre del tema: ningun dato de estudiantes sale del sistema.
@Component
public class WikipediaClient {

    private static final Logger log = LoggerFactory.getLogger(WikipediaClient.class);
    private static final int MAX_CARACTERES_RESUMEN = 700;

    // Articulo encontrado en Wikipedia
    public record Articulo(String titulo, String resumen, String imagen, String url) {
    }

    private final RestClient restClient;
    private final String userAgent;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public WikipediaClient(@Value("${wikipedia.base-url:https://es.wikipedia.org}") String baseUrl,
                           @Value("${wikipedia.user-agent:EducacionParaTodos/1.0 (https://github.com/SebastianUpc/educacion-para-todos)}") String userAgent,
                           @Value("${wikipedia.timeout-seconds:8}") long timeoutSeconds) {
        this.userAgent = userAgent;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    private static final int CANDIDATOS = 3;

    // Busca el articulo del tema: primero por el nombre exacto y, si no existe o
    // es una pagina de desambiguacion, con el buscador de texto completo de
    // Wikipedia (por ejemplo "El cuerpo humano" -> "Cuerpo humano"). Prueba los
    // primeros resultados hasta encontrar uno con resumen.
    // Devuelve vacio si no hay articulo o si Wikipedia no responde.
    public Optional<Articulo> buscarResumen(String tema) {
        try {
            Optional<Articulo> directo = resumen(tema);
            if (directo.isPresent()) {
                return directo;
            }
            for (String titulo : buscarTitulos(tema)) {
                Optional<Articulo> encontrado = resumen(titulo);
                if (encontrado.isPresent()) {
                    return encontrado;
                }
            }
            return Optional.empty();
        } catch (RestClientException ex) {
            log.warn("No se pudo consultar Wikipedia para '{}': {}", tema, ex.getMessage());
            return Optional.empty();
        }
    }

    // GET /api/rest_v1/page/summary/{titulo}
    private Optional<Articulo> resumen(String titulo) {
        String json;
        try {
            json = restClient.get()
                    .uri("/api/rest_v1/page/summary/{titulo}", titulo.trim().replace(' ', '_'))
                    .header("User-Agent", userAgent)
                    .header("Api-User-Agent", userAgent)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        }
        return leerResumen(json);
    }

    // GET /w/rest.php/v1/search/page?q=...&limit=3 (busqueda de texto completo)
    private List<String> buscarTitulos(String tema) {
        String json = restClient.get()
                .uri(uri -> uri.path("/w/rest.php/v1/search/page")
                        .queryParam("q", tema)
                        .queryParam("limit", CANDIDATOS)
                        .build())
                .header("User-Agent", userAgent)
                .header("Api-User-Agent", userAgent)
                .retrieve()
                .body(String.class);
        return leerTitulos(json);
    }

    // Respuesta: {"pages":[{"title":"..."}, ...]}
    List<String> leerTitulos(String json) {
        List<String> titulos = new ArrayList<>();
        try {
            for (JsonNode pagina : jsonMapper.readTree(json).path("pages")) {
                String titulo = pagina.path("title").asString("");
                if (!titulo.isBlank()) {
                    titulos.add(titulo);
                }
            }
        } catch (JacksonException ex) {
            // Sin resultados legibles: se devuelve la lista vacia
        }
        return titulos;
    }

    // Respuesta: {"type":"standard","title":"...","extract":"...",
    //             "thumbnail":{"source":"..."},"content_urls":{"desktop":{"page":"..."}}}
    Optional<Articulo> leerResumen(String json) {
        try {
            JsonNode raiz = jsonMapper.readTree(json);
            // Las paginas de desambiguacion no explican el concepto
            if (!"standard".equals(raiz.path("type").asString(""))) {
                return Optional.empty();
            }
            String resumen = raiz.path("extract").asString("").trim();
            if (resumen.isEmpty()) {
                return Optional.empty();
            }
            if (resumen.length() > MAX_CARACTERES_RESUMEN) {
                int corte = resumen.lastIndexOf(". ", MAX_CARACTERES_RESUMEN);
                resumen = corte > 0 ? resumen.substring(0, corte + 1) : resumen.substring(0, MAX_CARACTERES_RESUMEN) + "…";
            }
            String imagen = raiz.path("thumbnail").path("source").asString("");
            return Optional.of(new Articulo(
                    raiz.path("title").asString(""),
                    resumen,
                    imagen.isBlank() ? null : imagen,
                    raiz.path("content_urls").path("desktop").path("page").asString("")));
        } catch (JacksonException ex) {
            return Optional.empty();
        }
    }
}
