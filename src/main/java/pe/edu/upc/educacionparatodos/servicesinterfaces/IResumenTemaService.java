package pe.edu.upc.educacionparatodos.servicesinterfaces;

import pe.edu.upc.educacionparatodos.dtos.ResumenTemaDTO;

public interface IResumenTemaService {

    ResumenTemaDTO obtenerResumen(Long idTema);
}
