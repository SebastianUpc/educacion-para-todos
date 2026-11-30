package pe.edu.upc.educacionparatodos.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pe.edu.upc.educacionparatodos.entities.Evaluacion;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface IEvaluacionRepository extends JpaRepository<Evaluacion, Long> {

    List<Evaluacion> findByEstudianteIdOrderByFechaInicioDesc(Long estudianteId);

    // Query simple: lista las evaluaciones filtradas por su estado (EN_CURSO / FINALIZADA)
    List<Evaluacion> findByEstado(String estado);

    // Dashboard: evaluaciones de un grupo de estudiantes (todas y por estado)
    long countByEstudianteIdIn(Collection<Long> ids);

    long countByEstudianteIdInAndEstado(Collection<Long> ids, String estado);

    // Dashboard (grafico): evaluaciones por estado. Fila: [estado, cantidad]
    @Query("select e.estado, count(e) from Evaluacion e" +
            " where e.estudiante.id in :ids group by e.estado order by count(e) desc")
    List<Object[]> contarPorEstado(@Param("ids") Collection<Long> ids);

    // Dashboard (grafico): fechas de inicio desde una fecha, para agrupar por mes
    @Query("select e.fechaInicio from Evaluacion e" +
            " where e.estudiante.id in :ids and e.fechaInicio >= :desde")
    List<LocalDateTime> fechasInicioDesde(@Param("ids") Collection<Long> ids,
                                          @Param("desde") LocalDateTime desde);

    // Dashboard (grafico): evaluaciones por estudiante. Fila: [idEstudiante, cantidad]
    @Query("select e.estudiante.id, count(e) from Evaluacion e" +
            " where e.estudiante.id in :ids group by e.estudiante.id order by count(e) desc")
    List<Object[]> contarPorEstudiante(@Param("ids") Collection<Long> ids);

    // Query con JOIN: cuenta cuantas evaluaciones tiene rendidas cada estudiante.
    // Se agrupa por u.id y no por el nombre: el nombre no es unico, asi que agrupar
    // por el fusionaria en una sola fila a dos estudiantes que se llamen igual.
    // Se muestra nombre y apellido para poder distinguirlos.
    @Query(value = "select concat(u.nombre, ' ', u.apellido), count(e.id)\n" +
            " from usuarios u left join evaluaciones e\n" +
            " on u.id = e.estudiante_id\n" +
            " group by u.id, u.nombre, u.apellido\n" +
            " order by count(e.id) desc", nativeQuery = true)
    List<Object[]> contarEvaluacionesPorEstudiante();
}
