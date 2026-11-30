package pe.edu.upc.educacionparatodos.controllers;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.modelmapper.ModelMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pe.edu.upc.educacionparatodos.dtos.EvaluacionDTO;
import pe.edu.upc.educacionparatodos.dtos.EvaluacionesPorEstudianteDTO;
import pe.edu.upc.educacionparatodos.entities.Evaluacion;
import pe.edu.upc.educacionparatodos.entities.Usuario;
import pe.edu.upc.educacionparatodos.exceptions.BusinessRuleException;
import pe.edu.upc.educacionparatodos.exceptions.ResourceNotFoundException;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IEvaluacionService;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IAlcanceAcademicoService;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IUsuarioService;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/evaluaciones")
@SecurityRequirement(name = "bearerAuth")
public class EvaluacionController {

    private static final String ESTADO_EN_CURSO = "EN_CURSO";
    private static final String ESTADO_FINALIZADA = "FINALIZADA";

    private final IEvaluacionService eS;
    private final IUsuarioService uS;
    private final ModelMapper modelMapper;
    private final IAlcanceAcademicoService alcance;

    public EvaluacionController(IEvaluacionService eS, IUsuarioService uS, ModelMapper modelMapper,
                                IAlcanceAcademicoService alcance) {
        this.eS = eS;
        this.uS = uS;
        this.modelMapper = modelMapper;
        this.alcance = alcance;
    }

    // Alcance por rol: ADMIN ve todo, DOCENTE su aula, ESTUDIANTE lo suyo y
    // APODERADO lo de sus hijos (ver IAlcanceAcademicoService)
    private List<Evaluacion> soloVisibles(List<Evaluacion> evaluaciones) {
        if (alcance.esAdmin()) {
            return evaluaciones;
        }
        Set<Long> visibles = alcance.idsEstudiantesVisibles();
        return evaluaciones.stream()
                .filter(e -> e.getEstudiante() != null && visibles.contains(e.getEstudiante().getId()))
                .toList();
    }

    private Long idEstudiante(Evaluacion evaluacion) {
        return evaluacion.getEstudiante() != null ? evaluacion.getEstudiante().getId() : null;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE','ESTUDIANTE','APODERADO')")
    public ResponseEntity<List<EvaluacionDTO>> listar() {
        List<EvaluacionDTO> lista = soloVisibles(eS.list())
                .stream()
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE','ESTUDIANTE','APODERADO')")
    public ResponseEntity<EvaluacionDTO> buscarId(@PathVariable Long id) {
        Evaluacion evaluacion = eS.listId(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe una evaluación con el id: " + id
                ));
        alcance.validarPuedeVerEstudiante(idEstudiante(evaluacion));

        return ResponseEntity.ok(convertirADTO(evaluacion));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE')")
    public ResponseEntity<EvaluacionDTO> registrar(@Valid @RequestBody EvaluacionDTO dto) {
        // Un DOCENTE solo registra evaluaciones para los estudiantes de su aula
        alcance.validarPuedeVerEstudiante(dto.getIdEstudiante());
        Usuario estudiante = uS.listId(dto.getIdEstudiante())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un estudiante con el id: " + dto.getIdEstudiante()
                ));

        Evaluacion evaluacion = modelMapper.map(dto, Evaluacion.class);
        evaluacion.setId(null);
        evaluacion.setEstudiante(estudiante);
        evaluacion.setEstado(ESTADO_EN_CURSO);

        eS.insert(evaluacion);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(evaluacion.getId())
                .toUri();

        return ResponseEntity.created(location).body(convertirADTO(evaluacion));
    }

    @PutMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE')")
    public ResponseEntity<EvaluacionDTO> actualizar(@Valid @RequestBody EvaluacionDTO dto) {
        Evaluacion evaluacion = eS.listId(dto.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe una evaluación con el id: " + dto.getId()
                ));
        alcance.validarPuedeVerEstudiante(idEstudiante(evaluacion));
        alcance.validarPuedeVerEstudiante(dto.getIdEstudiante());

        if (ESTADO_FINALIZADA.equals(evaluacion.getEstado())) {
            throw new BusinessRuleException(
                    "La evaluación ya se encuentra finalizada y no puede modificarse"
            );
        }

        Usuario estudiante = uS.listId(dto.getIdEstudiante())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un estudiante con el id: " + dto.getIdEstudiante()
                ));

        // Si no se envia el estado se conserva; si se envia, solo se aceptan los dos validos
        String nuevoEstado = dto.getEstado() == null || dto.getEstado().isBlank()
                ? evaluacion.getEstado()
                : dto.getEstado().trim().toUpperCase();
        if (!ESTADO_EN_CURSO.equals(nuevoEstado) && !ESTADO_FINALIZADA.equals(nuevoEstado)) {
            throw new BusinessRuleException("El estado debe ser EN_CURSO o FINALIZADA");
        }

        evaluacion.setEstudiante(estudiante);
        evaluacion.setEstado(nuevoEstado);

        if (ESTADO_FINALIZADA.equals(nuevoEstado)) {
            evaluacion.setFechaFin(LocalDateTime.now());
        }

        eS.update(evaluacion);

        return ResponseEntity.ok(convertirADTO(evaluacion));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        Evaluacion evaluacion = eS.listId(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe una evaluación con el id: " + id
                ));
        alcance.validarPuedeVerEstudiante(idEstudiante(evaluacion));

        eS.delete(evaluacion.getId());

        return ResponseEntity.noContent().build();
    }

    // Query simple: lista las evaluaciones filtradas por su estado
    @GetMapping("/estados")
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE','ESTUDIANTE','APODERADO')")
    public ResponseEntity<List<EvaluacionDTO>> buscarPorEstado(@RequestParam String estado) {
        List<EvaluacionDTO> lista = soloVisibles(eS.listarPorEstado(estado))
                .stream()
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    // Query simple: historial de evaluaciones de un estudiante, de la mas reciente a la mas antigua
    @GetMapping("/estudiante/{idEstudiante}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE','ESTUDIANTE','APODERADO')")
    public ResponseEntity<List<EvaluacionDTO>> listarPorEstudiante(@PathVariable Long idEstudiante) {
        alcance.validarPuedeVerEstudiante(idEstudiante);
        uS.listId(idEstudiante)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un estudiante con el id: " + idEstudiante
                ));

        List<EvaluacionDTO> lista = eS.listarPorEstudiante(idEstudiante)
                .stream()
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    // Query con JOIN: cuantas evaluaciones tiene rendidas cada estudiante
    @GetMapping("/cantidades")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<EvaluacionesPorEstudianteDTO>> contarPorEstudiante() {
        List<EvaluacionesPorEstudianteDTO> lista = eS.contarEvaluacionesPorEstudiante()
                .stream()
                .map(item -> {
                    EvaluacionesPorEstudianteDTO dto = new EvaluacionesPorEstudianteDTO();
                    dto.setNombre((String) item[0]);
                    dto.setCantidad(((Number) item[1]).longValue());
                    return dto;
                })
                .toList();

        return ResponseEntity.ok(lista);
    }

    private EvaluacionDTO convertirADTO(Evaluacion evaluacion) {
        EvaluacionDTO dto = modelMapper.map(evaluacion, EvaluacionDTO.class);
        dto.setIdEstudiante(
                evaluacion.getEstudiante() != null ? evaluacion.getEstudiante().getId() : null
        );
        return dto;
    }
}
