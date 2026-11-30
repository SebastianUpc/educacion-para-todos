package pe.edu.upc.educacionparatodos.dtos;

// HU-106: un punto de un grafico del dashboard (etiqueta + valor)
public class GraficoItemDTO {

    private String etiqueta;

    private Double valor;

    public GraficoItemDTO() {
    }

    public GraficoItemDTO(String etiqueta, Double valor) {
        this.etiqueta = etiqueta;
        this.valor = valor;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public void setEtiqueta(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public Double getValor() {
        return valor;
    }

    public void setValor(Double valor) {
        this.valor = valor;
    }
}
