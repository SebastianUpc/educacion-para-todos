package pe.edu.upc.educacionparatodos.controllers;

import jakarta.validation.Valid;
import org.modelmapper.ModelMapper;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pe.edu.upc.educacionparatodos.dtos.UsuarioDTO;
import pe.edu.upc.educacionparatodos.dtos.UsuariosPorRolDTO;
import pe.edu.upc.educacionparatodos.entities.Aula;
import pe.edu.upc.educacionparatodos.entities.Rol;
import pe.edu.upc.educacionparatodos.entities.Usuario;
import pe.edu.upc.educacionparatodos.exceptions.BusinessRuleException;
import pe.edu.upc.educacionparatodos.exceptions.ResourceNotFoundException;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IAulaService;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IRolService;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IUsuarioService;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IAlcanceAcademicoService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@SecurityRequirement(name = "bearerAuth")
public class UsuarioController {

    private static final String ESTADO_ACTIVO = "ACTIVO";
    private static final String ESTADO_INACTIVO = "INACTIVO";

    private final IUsuarioService uS;
    private final IRolService rS;
    private final IAulaService aS;
    private final ModelMapper modelMapper;
    private final PasswordEncoder passwordEncoder;
    private final IAlcanceAcademicoService alcance;

    public UsuarioController(IUsuarioService uS, IRolService rS, IAulaService aS,
                             ModelMapper modelMapper, PasswordEncoder passwordEncoder,
                             IAlcanceAcademicoService alcance) {
        this.uS = uS;
        this.rS = rS;
        this.aS = aS;
        this.modelMapper = modelMapper;
        this.passwordEncoder = passwordEncoder;
        this.alcance = alcance;
    }

    // DOCENTE no gestiona usuarios (registrar, editar, buscar y reportes son solo
    // de ADMIN), pero necesita el listado para el desplegable de estudiante en
    // Evaluaciones. Por eso a un DOCENTE solo se le devuelven los estudiantes de su aula.
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE')")
    public ResponseEntity<List<UsuarioDTO>> listar() {
        List<Usuario> usuarios = alcance.esAdmin() ? uS.list() : alcance.estudiantesVisibles();
        List<UsuarioDTO> lista = usuarios
                .stream()
                .filter(u -> !ESTADO_INACTIVO.equals(u.getEstado()))
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE','ESTUDIANTE','APODERADO')")
    public ResponseEntity<UsuarioDTO> buscarId(@PathVariable Long id) {
        Usuario usuario = uS.listId(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un usuario con el id: " + id
                ));

        // Cada perfil ve su propio usuario; ademas DOCENTE ve a los estudiantes de su
        // aula y APODERADO a sus hijos. ADMIN ve a todos.
        boolean esElMismo = usuario.getId().equals(alcance.usuarioActual().getId());
        if (!esElMismo) {
            alcance.validarPuedeVerEstudiante(usuario.getId());
        }

        return ResponseEntity.ok(convertirADTO(usuario));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioDTO> registrar(@Valid @RequestBody UsuarioDTO dto) {
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new BusinessRuleException("La contraseña es obligatoria");
        }

        if (uS.existsByEmail(dto.getEmail())) {
            throw new BusinessRuleException(
                    "Ya existe un usuario registrado con el correo: " + dto.getEmail()
            );
        }

        Usuario usuario = modelMapper.map(dto, Usuario.class);
        usuario.setId(null);
        usuario.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        usuario.setRol(buscarRol(dto.getIdRol()));
        usuario.setAula(buscarAula(dto.getIdAula()));
        usuario.setApoderado(buscarApoderado(dto.getIdApoderado()));
        usuario.setEstado(ESTADO_ACTIVO);

        uS.insert(usuario);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(usuario.getId())
                .toUri();

        return ResponseEntity.created(location).body(convertirADTO(usuario));
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UsuarioDTO> actualizar(@Valid @RequestBody UsuarioDTO dto) {
        Usuario usuario = uS.listId(dto.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un usuario con el id: " + dto.getId()
                ));

        boolean cambioDeCorreo = !usuario.getEmail().equals(dto.getEmail());
        if (cambioDeCorreo && uS.existsByEmail(dto.getEmail())) {
            throw new BusinessRuleException(
                    "El correo ya pertenece a otro usuario: " + dto.getEmail()
            );
        }

        usuario.setNombre(dto.getNombre());
        usuario.setApellido(dto.getApellido());
        usuario.setEmail(dto.getEmail());
        usuario.setRol(buscarRol(dto.getIdRol()));
        usuario.setAula(buscarAula(dto.getIdAula()));
        usuario.setApoderado(buscarApoderado(dto.getIdApoderado()));
        usuario.setEstado(validarEstado(dto.getEstado()));

        uS.update(usuario);

        return ResponseEntity.ok(convertirADTO(usuario));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        Usuario usuario = uS.listId(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un usuario con el id: " + id
                ));

        usuario.setEstado(ESTADO_INACTIVO);
        uS.update(usuario);

        return ResponseEntity.noContent().build();
    }

    private Rol buscarRol(Long idRol) {
        return rS.listId(idRol)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un rol con el id: " + idRol
                ));
    }

    private Aula buscarAula(Long idAula) {
        if (idAula == null) {
            return null;
        }
        return aS.listId(idAula)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un aula con el id: " + idAula
                ));
    }

    private Usuario buscarApoderado(Long idApoderado) {
        if (idApoderado == null) {
            return null;
        }
        return uS.listId(idApoderado)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un apoderado con el id: " + idApoderado
                ));
    }

    // Query simple: lista los usuarios filtrados por su estado
    @GetMapping("/estados")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UsuarioDTO>> buscarPorEstado(@RequestParam String estado) {
        List<UsuarioDTO> lista = uS.listarPorEstado(estado)
                .stream()
                .map(this::convertirADTO)
                .toList();

        return ResponseEntity.ok(lista);
    }

    // Query con JOIN: cuantos usuarios hay registrados en cada rol
    @GetMapping("/cantidades")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UsuariosPorRolDTO>> contarPorRol() {
        List<UsuariosPorRolDTO> lista = uS.contarUsuariosPorRol()
                .stream()
                .map(item -> {
                    UsuariosPorRolDTO dto = new UsuariosPorRolDTO();
                    dto.setNombreRol((String) item[0]);
                    dto.setCantidad(((Number) item[1]).longValue());
                    return dto;
                })
                .toList();

        return ResponseEntity.ok(lista);
    }

    // El estado se puede cambiar al actualizar: es la unica forma de reactivar a un
    // usuario dado de baja, porque la eliminacion es logica y solo lo pasa a INACTIVO.
    // Si no se envia nada se conserva ACTIVO, que es el valor con el que se registra.
    private String validarEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            return ESTADO_ACTIVO;
        }

        String limpio = estado.trim().toUpperCase();
        if (!ESTADO_ACTIVO.equals(limpio) && !ESTADO_INACTIVO.equals(limpio)) {
            throw new BusinessRuleException(
                    "El estado debe ser " + ESTADO_ACTIVO + " o " + ESTADO_INACTIVO
            );
        }

        return limpio;
    }

    private UsuarioDTO convertirADTO(Usuario usuario) {
        UsuarioDTO dto = modelMapper.map(usuario, UsuarioDTO.class);
        dto.setPassword(null);
        dto.setIdRol(usuario.getRol() != null ? usuario.getRol().getId() : null);
        dto.setIdAula(usuario.getAula() != null ? usuario.getAula().getId() : null);
        dto.setIdApoderado(usuario.getApoderado() != null ? usuario.getApoderado().getId() : null);
        return dto;
    }
}
