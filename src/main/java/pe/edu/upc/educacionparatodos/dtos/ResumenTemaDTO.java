package pe.edu.upc.educacionparatodos.dtos;

// Resumen de un tema tomado de Wikipedia (tercera API externa).
// encontrado = false si Wikipedia no tiene un articulo para el tema o no respondio.
public class ResumenTemaDTO {

    private Long idTema;

    private String tema;

    private boolean encontrado;

    private String titulo;

    private String resumen;

    private String imagen;

    // Enlace al articulo: el contenido de Wikipedia exige citar la fuente
    private String url;

    public ResumenTemaDTO() {
    }

    public static ResumenTemaDTO noEncontrado(Long idTema, String tema) {
        ResumenTemaDTO dto = new ResumenTemaDTO();
        dto.setIdTema(idTema);
        dto.setTema(tema);
        dto.setEncontrado(false);
        return dto;
    }

    public Long getIdTema() {
        return idTema;
    }

    public void setIdTema(Long idTema) {
        this.idTema = idTema;
    }

    public String getTema() {
        return tema;
    }

    public void setTema(String tema) {
        this.tema = tema;
    }

    public boolean isEncontrado() {
        return encontrado;
    }

    public void setEncontrado(boolean encontrado) {
        this.encontrado = encontrado;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getResumen() {
        return resumen;
    }

    public void setResumen(String resumen) {
        this.resumen = resumen;
    }

    public String getImagen() {
        return imagen;
    }

    public void setImagen(String imagen) {
        this.imagen = imagen;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }
}
