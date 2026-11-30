package pe.edu.upc.educacionparatodos.servicesimplements;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import pe.edu.upc.educacionparatodos.entities.Aula;
import pe.edu.upc.educacionparatodos.entities.Usuario;
import pe.edu.upc.educacionparatodos.repositories.IUsuarioRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Alcance por rol: que estudiantes puede ver cada perfil
class AlcanceAcademicoServiceImplementTest {

    private IUsuarioRepository repo;
    private AlcanceAcademicoServiceImplement alcance;

    private final Usuario ana = usuario(1L, "ana@demo.pe");
    private final Usuario luis = usuario(2L, "luis@demo.pe");
    private final Usuario rosa = usuario(3L, "rosa@demo.pe");

    @BeforeEach
    void setUp() {
        repo = mock(IUsuarioRepository.class);
        alcance = new AlcanceAcademicoServiceImplement(repo);
        when(repo.findByRolNombreIgnoreCaseAndEstado(anyString(), anyString())).thenReturn(List.of(ana, luis, rosa));
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private static Usuario usuario(Long id, String email) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setEmail(email);
        return u;
    }

    private void sesion(Usuario usuario, String rol) {
        when(repo.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                usuario.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }

    @Test
    @DisplayName("ADMIN puede ver a cualquier estudiante")
    void admin() {
        sesion(usuario(9L, "admin@demo.pe"), "ADMIN");

        assertThat(alcance.esAdmin()).isTrue();
        assertThat(alcance.puedeVerEstudiante(3L)).isTrue();
    }

    @Test
    @DisplayName("DOCENTE solo ve a los estudiantes de su aula")
    void docente() {
        Usuario docente = usuario(8L, "docente@demo.pe");
        Aula aula = new Aula();
        aula.setId(50L);
        docente.setAula(aula);
        sesion(docente, "DOCENTE");
        when(repo.findByAulaIdAndRolNombreIgnoreCaseAndEstado(eq(50L), anyString(), anyString()))
                .thenReturn(List.of(ana, luis));

        assertThat(alcance.idsEstudiantesVisibles()).containsExactlyInAnyOrder(1L, 2L);
        assertThat(alcance.puedeVerEstudiante(3L)).isFalse();
    }

    @Test
    @DisplayName("ESTUDIANTE solo se ve a si mismo")
    void estudiante() {
        sesion(ana, "ESTUDIANTE");

        assertThat(alcance.idsEstudiantesVisibles()).containsExactly(1L);
        assertThatThrownBy(() -> alcance.validarPuedeVerEstudiante(2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("APODERADO solo ve a sus hijos")
    void apoderado() {
        Usuario apoderado = usuario(7L, "apoderado@demo.pe");
        sesion(apoderado, "APODERADO");
        when(repo.findByApoderadoIdAndRolNombreIgnoreCaseAndEstado(eq(7L), anyString(), anyString()))
                .thenReturn(List.of(rosa));

        assertThat(alcance.idsEstudiantesVisibles()).containsExactly(3L);
        assertThat(alcance.puedeVerEstudiante(1L)).isFalse();
    }
}
