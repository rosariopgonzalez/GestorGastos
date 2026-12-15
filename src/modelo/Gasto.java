package modelo;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public abstract class Gasto implements Serializable {
    protected String descripcion;
    protected double monto;
    protected String pagadoPor;
    protected String rutaComprobante; // guarda la ruta del archivo en disco 

    public Gasto(String descripcion, double monto, String pagadoPor, String rutaComprobante) {
        this.descripcion = descripcion;
        this.monto = monto;
        this.pagadoPor = pagadoPor;
        this.rutaComprobante = rutaComprobante;
    }

    // cada tipo de gasto calcula cuanto le toca poner a cada uno
    public abstract Map<String, Double> calcularDivision(List<String> participantes);

    public String getDescripcion() { return descripcion; }
    public double getMonto() { return monto; }
    public String getPagadoPor() { return pagadoPor; }
    public String getRutaComprobante() { return rutaComprobante; }
}