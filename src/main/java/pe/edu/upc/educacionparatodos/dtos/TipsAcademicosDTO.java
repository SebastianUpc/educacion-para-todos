package pe.edu.upc.educacionparatodos.dtos;

import java.util.List;

// Tips academicos que se muestran en el home.
// fuente: "GROQ" si los genero la IA, "RESPALDO" si son los tips fijos del sistema.
public class TipsAcademicosDTO {

    private List<String> tips;

    private String fuente;

    public TipsAcademicosDTO() {
    }

    public TipsAcademicosDTO(List<String> tips, String fuente) {
        this.tips = tips;
        this.fuente = fuente;
    }

    public List<String> getTips() {
        return tips;
    }

    public void setTips(List<String> tips) {
        this.tips = tips;
    }

    public String getFuente() {
        return fuente;
    }

    public void setFuente(String fuente) {
        this.fuente = fuente;
    }
}
