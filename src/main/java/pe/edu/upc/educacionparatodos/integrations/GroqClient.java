package pe.edu.upc.educacionparatodos.integrations;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import pe.edu.upc.educacionparatodos.exceptions.IaServiceException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Segunda API externa: Groq (tips academicos para el home).
// Unico punto del backend que habla con Groq. La API key se lee de la variable
// de entorno GROQ_API_KEY, viaja solo en la cabecera Authorization desde el
// servidor y nunca llega al frontend ni a los logs.
// A Groq no se le envia ningun dato de estudiantes: solo se le piden consejos generales.
@Component
public class GroqClient {

    private static final Logger log = LoggerFactory.getLogger(GroqClient.class);
    private static final int MAX_CARACTERES_TIP = 220;

    private static final String INSTRUCCIONES_SISTEMA = """
            Eres un orientador escolar del Peru que escribe consejos de estudio para
            estudiantes de primaria y secundaria.

            Reglas:
            - Cada consejo es breve (maximo 25 palabras), positivo y practico.
            - Escribe en espanol claro, sin tecnicismos.
            - Los consejos no se repiten entre si.
            - No menciones marcas, sitios web ni datos personales.

            Responde UNICAMENTE con un JSON con esta forma exacta:
            {"tips":["...","..."]}
            """;

    private final String apiKey;
    private final String model;
    private final RestClient restClient;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public GroqClient(@Value("${groq.api-key:}") String apiKey,
                      @Value("${groq.model:llama-3.3-70b-versatile}") String model,
                      @Value("${groq.base-url:https://api.groq.com/openai/v1}") String baseUrl,
                      @Value("${groq.timeout-seconds:20}") long timeoutSeconds) {
        this.apiKey = apiKey;
        this.model = model;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public boolean estaConfigurado() {
        return apiKey != null && !apiKey.isBlank();
    }

    // Pide a Groq una lista de tips academicos. Lanza IaServiceException si falla.
    public List<String> generarTips(int cantidad) {
        if (!estaConfigurado()) {
            throw new IaServiceException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de tips no está configurado (falta GROQ_API_KEY).");
        }

        String pedido = "Genera " + cantidad + " consejos academicos distintos sobre organizacion del tiempo, "
                + "tecnicas de estudio, lectura, matematica, descanso y preparacion de examenes.";

        // API compatible con OpenAI: /chat/completions con respuesta en modo JSON
        Map<String, Object> cuerpo = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", INSTRUCCIONES_SISTEMA),
                        Map.of("role", "user", "content", pedido)),
                "temperature", 0.9,
                "response_format", Map.of("type", "json_object"));

        String respuesta;
        try {
            respuesta = restClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException ex) {
            log.warn("Groq respondio {} al generar tips", ex.getStatusCode().value());
            throw new IaServiceException(HttpStatus.BAD_GATEWAY,
                    "Groq rechazó la solicitud (" + ex.getStatusCode().value() + ").", ex);
        } catch (RestClientException ex) {
            log.warn("No se pudo contactar a Groq: {}", ex.getMessage());
            throw new IaServiceException(HttpStatus.GATEWAY_TIMEOUT,
                    "No se pudo contactar al servicio de tips.", ex);
        }

        return extraerTips(respuesta);
    }

    // Respuesta: {"choices":[{"message":{"content":"{\"tips\":[...]}"}}]}
    List<String> extraerTips(String respuesta) {
        try {
            String contenido = jsonMapper.readTree(respuesta)
                    .path("choices").path(0).path("message").path("content").asString("");
            List<String> tips = new ArrayList<>();
            for (JsonNode tip : jsonMapper.readTree(contenido).path("tips")) {
                String texto = tip.asString("").trim();
                if (!texto.isEmpty() && texto.length() <= MAX_CARACTERES_TIP && !tips.contains(texto)) {
                    tips.add(texto);
                }
            }
            if (tips.isEmpty()) {
                throw new IaServiceException(HttpStatus.BAD_GATEWAY, "Groq no devolvió tips.");
            }
            return tips;
        } catch (JacksonException ex) {
            throw new IaServiceException(HttpStatus.BAD_GATEWAY,
                    "La respuesta de Groq no tiene un formato válido.", ex);
        }
    }
}
