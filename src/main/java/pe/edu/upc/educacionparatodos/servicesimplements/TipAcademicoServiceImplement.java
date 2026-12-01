package pe.edu.upc.educacionparatodos.servicesimplements;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pe.edu.upc.educacionparatodos.dtos.TipsAcademicosDTO;
import pe.edu.upc.educacionparatodos.exceptions.IaServiceException;
import pe.edu.upc.educacionparatodos.integrations.GroqClient;
import pe.edu.upc.educacionparatodos.servicesinterfaces.ITipAcademicoService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

// Tips academicos del home (segunda API: Groq).
//
// - Cache: los tips se piden a Groq una vez cada cierto tiempo (por defecto 60 min)
//   y se reparten desde memoria. Asi, aunque muchos usuarios abran el home, Groq
//   recibe muy pocas peticiones y nadie puede agotar la cuota recargando la pagina.
// - Respaldo: si Groq no esta configurado o falla, se muestran tips fijos y se
//   vuelve a intentar en unos minutos. El home nunca se queda sin tips.
@Service
public class TipAcademicoServiceImplement implements ITipAcademicoService {

    private static final Logger log = LoggerFactory.getLogger(TipAcademicoServiceImplement.class);

    static final String FUENTE_GROQ = "GROQ";
    static final String FUENTE_RESPALDO = "RESPALDO";
    private static final int CANTIDAD = 12;
    private static final Duration REINTENTO = Duration.ofMinutes(5);

    static final List<String> TIPS_RESPALDO = List.of(
            "Estudia en bloques de 25 minutos y descansa 5: tu cerebro retiene más con pausas cortas.",
            "Antes de leer un texto, mira el título y las imágenes para anticipar de qué trata.",
            "Explica lo que aprendiste a otra persona: si puedes enseñarlo, lo entendiste.",
            "Repasa tus apuntes el mismo día de la clase: recordarás mucho más en el examen.",
            "En matemática, practica con ejercicios variados; no basta con leer la solución.",
            "Dormir bien la noche anterior ayuda más en un examen que estudiar hasta tarde.",
            "Haz una lista de tareas por la mañana y empieza por la más importante.",
            "Subraya solo las ideas principales; si subrayas todo, nada destaca.",
            "Cuando te equivoques en un ejercicio, anota por qué: así no repites el error.",
            "Ten un lugar fijo para estudiar, ordenado y sin el celular a la mano.");

    private final GroqClient groqClient;
    private final Duration duracionCache;
    private final Clock clock;

    private List<String> tips;
    private String fuente;
    private Instant venceEn = Instant.MIN;

    @Autowired
    public TipAcademicoServiceImplement(GroqClient groqClient,
                                        @Value("${groq.cache-minutes:60}") long minutosCache) {
        this(groqClient, Duration.ofMinutes(minutosCache), Clock.systemUTC());
    }

    // Constructor para las pruebas: permite controlar la hora
    TipAcademicoServiceImplement(GroqClient groqClient, Duration duracionCache, Clock clock) {
        this.groqClient = groqClient;
        this.duracionCache = duracionCache;
        this.clock = clock;
    }

    @Override
    public synchronized TipsAcademicosDTO obtenerTips() {
        Instant ahora = clock.instant();
        if (tips == null || !ahora.isBefore(venceEn)) {
            refrescar(ahora);
        }
        return new TipsAcademicosDTO(tips, fuente);
    }

    private void refrescar(Instant ahora) {
        if (groqClient.estaConfigurado()) {
            try {
                tips = List.copyOf(groqClient.generarTips(CANTIDAD));
                fuente = FUENTE_GROQ;
                venceEn = ahora.plus(duracionCache);
                return;
            } catch (IaServiceException ex) {
                log.warn("No se pudieron obtener tips de Groq: {}", ex.getMessage());
            }
        } else {
            // Antes esto pasaba en silencio y era imposible distinguir "la clave
            // no esta puesta" de "Groq fallo": las dos terminaban en el respaldo.
            log.warn("Groq no esta configurado (GROQ_API_KEY vacia): se muestran los tips de respaldo");
        }
        // Si ya habia tips de Groq se siguen mostrando; si no, los de respaldo
        if (tips == null) {
            tips = TIPS_RESPALDO;
            fuente = FUENTE_RESPALDO;
        }
        venceEn = ahora.plus(REINTENTO);
    }
}
