package pe.edu.upc.educacionparatodos.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.upc.educacionparatodos.dtos.ResumenTemaDTO;
import pe.edu.upc.educacionparatodos.servicesinterfaces.IResumenTemaService;

// Tercera API externa: resumen de un tema desde Wikipedia en espanol.
// Si Wikipedia no tiene el articulo o no responde, devuelve encontrado = false
// (no un error), para que la pantalla siga funcionando.
@RestController
@RequestMapping("/api/temas")
@SecurityRequirement(name = "bearerAuth")
public class ResumenTemaController {

    private final IResumenTemaService rS;

    public ResumenTemaController(IResumenTemaService rS) {
        this.rS = rS;
    }

    @Operation(summary = "Resumen del tema tomado de Wikipedia (¿Qué es...?)")
    @GetMapping("/{id}/resumen")
    @PreAuthorize("hasAnyRole('ADMIN','DOCENTE','ESTUDIANTE','APODERADO')")
    public ResponseEntity<ResumenTemaDTO> resumen(@PathVariable Long id) {
        return ResponseEntity.ok(rS.obtenerResumen(id));
    }
}
