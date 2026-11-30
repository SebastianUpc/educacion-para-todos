package pe.edu.upc.educacionparatodos.servicesimplements;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pe.edu.upc.educacionparatodos.dtos.ResumenTemaDTO;
import pe.edu.upc.educacionparatodos.entities.Tema;
import pe.edu.upc.educacionparatodos.integrations.WikipediaClient;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IResumenTemaService;
import pe.edu.upc.educacionparatodos.servicesinterfaces.ITemaService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// Resumen de cada tema desde Wikipedia (tercera API externa).
// Cache por tema: Wikipedia limita las peticiones por cliente, asi que cada
// resumen se pide una vez y se reutiliza (por defecto 24 horas). Si Wikipedia
// no tiene el articulo, tambien se recuerda para no preguntar de nuevo enseguida.
@Service
public class ResumenTemaServiceImplement implements IResumenTemaService {

    private static final Duration REINTENTO_SI_FALLA = Duration.ofMinutes(10);

    private record EnCache(ResumenTemaDTO resumen, Instant venceEn) {
    }

    private final ITemaService temaService;
    private final WikipediaClient wikipediaClient;
    private final Duration duracionCache;
    private final Clock clock;
    private final Map<Long, EnCache> cache = new ConcurrentHashMap<>();

    @Autowired
    public ResumenTemaServiceImplement(ITemaService temaService,
                                       WikipediaClient wikipediaClient,
                                       @Value("${wikipedia.cache-hours:24}") long horasCache) {
        this(temaService, wikipediaClient, Duration.ofHours(horasCache), Clock.systemUTC());
    }

    // Constructor para las pruebas: permite controlar la hora
    ResumenTemaServiceImplement(ITemaService temaService, WikipediaClient wikipediaClient,
                                Duration duracionCache, Clock clock) {
        this.temaService = temaService;
        this.wikipediaClient = wikipediaClient;
        this.duracionCache = duracionCache;
        this.clock = clock;
    }

    @Override
    public ResumenTemaDTO obtenerResumen(Long idTema) {
        // Lanza ResourceNotFoundException (404) si el tema no existe
        Tema tema = temaService.findById(idTema);
        Instant ahora = clock.instant();

        EnCache guardado = cache.get(idTema);
        if (guardado != null && ahora.isBefore(guardado.venceEn())
                && tema.getNombre().equals(guardado.resumen().getTema())) {
            return guardado.resumen();
        }

        Optional<WikipediaClient.Articulo> articulo = wikipediaClient.buscarResumen(tema.getNombre());
        ResumenTemaDTO dto;
        Duration vigencia;
        if (articulo.isPresent()) {
            WikipediaClient.Articulo a = articulo.get();
            dto = new ResumenTemaDTO();
            dto.setIdTema(idTema);
            dto.setTema(tema.getNombre());
            dto.setEncontrado(true);
            dto.setTitulo(a.titulo());
            dto.setResumen(a.resumen());
            dto.setImagen(a.imagen());
            dto.setUrl(a.url());
            vigencia = duracionCache;
        } else {
            dto = ResumenTemaDTO.noEncontrado(idTema, tema.getNombre());
            vigencia = REINTENTO_SI_FALLA;
        }
        cache.put(idTema, new EnCache(dto, ahora.plus(vigencia)));
        return dto;
    }
}
