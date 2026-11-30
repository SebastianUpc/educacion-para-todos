package pe.edu.upc.educacionparatodos.controllers;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.upc.educacionparatodos.dtos.TipsAcademicosDTO;
import pe.edu.upc.educacionparatodos.servicesinterfaces.ITipAcademicoService;

// Tips academicos para el home (segunda API externa: Groq).
// Es publico (sin token) porque el home se ve antes de iniciar sesion y los tips
// no contienen datos de nadie. Groq no se llama en cada peticion: el servicio
// usa una cache, asi que este endpoint no permite agotar la cuota de la API.
@RestController
@RequestMapping("/api/tips")
public class TipAcademicoController {

    private final ITipAcademicoService tS;

    public TipAcademicoController(ITipAcademicoService tS) {
        this.tS = tS;
    }

    @Operation(summary = "Tips académicos generados con IA (Groq) para mostrar en el home")
    @GetMapping
    public ResponseEntity<TipsAcademicosDTO> listar() {
        return ResponseEntity.ok(tS.obtenerTips());
    }
}
