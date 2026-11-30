package pe.edu.upc.educacionparatodos.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import pe.edu.upc.educacionparatodos.entities.Rol;
import pe.edu.upc.educacionparatodos.entities.Usuario;
import pe.edu.upc.educacionparatodos.repositories.IUsuarioRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CustomUserDetailsServiceTest {

    private UserDetails cargar(String estado) {
        Rol rol = new Rol();
        rol.setNombre("ESTUDIANTE");
        Usuario usuario = new Usuario();
        usuario.setEmail("ana@demo.pe");
        usuario.setPasswordHash("$2a$10$hash");
        usuario.setRol(rol);
        usuario.setEstado(estado);

        IUsuarioRepository repo = mock(IUsuarioRepository.class);
        when(repo.findByEmail("ana@demo.pe")).thenReturn(Optional.of(usuario));
        return new CustomUserDetailsService(repo).loadUserByUsername("ana@demo.pe");
    }

    @Test
    @DisplayName("Un usuario dado de baja (INACTIVO) no puede iniciar sesion")
    void inactivoDeshabilitado() {
        assertThat(cargar("INACTIVO").isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Un usuario ACTIVO si puede iniciar sesion, con su rol prefijado")
    void activoHabilitado() {
        UserDetails usuario = cargar("ACTIVO");

        assertThat(usuario.isEnabled()).isTrue();
        assertThat(usuario.getAuthorities()).extracting("authority").containsExactly("ROLE_ESTUDIANTE");
    }
}
