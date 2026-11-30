package pe.edu.upc.educacionparatodos.servicesinterfaces;

import pe.edu.upc.educacionparatodos.entities.Usuario;

import java.util.List;
import java.util.Set;

// Decide que estudiantes puede ver el usuario que inicio sesion:
//   ADMIN      -> todos los estudiantes
//   DOCENTE    -> los estudiantes de su aula (HU-106 CA02)
//   ESTUDIANTE -> solo el mismo
//   APODERADO  -> solo sus hijos (estudiantes que lo tienen como apoderado)
// Los controladores lo usan para filtrar evaluaciones, progresos y respuestas,
// asi nadie ve los datos academicos de estudiantes que no le corresponden.
public interface IAlcanceAcademicoService {

    Usuario usuarioActual();

    boolean esAdmin();

    List<Usuario> estudiantesVisibles();

    Set<Long> idsEstudiantesVisibles();

    // true si el usuario actual puede ver los datos de ese estudiante
    boolean puedeVerEstudiante(Long idEstudiante);

    // Lanza 403 si el usuario actual no puede ver los datos de ese estudiante
    void validarPuedeVerEstudiante(Long idEstudiante);

    // Lanza 404 si el estudiante no existe y 403 si no esta dentro del alcance
    Usuario validarEstudianteVisible(Long idEstudiante);
}
