package modelo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GastoIndividual extends Gasto {
    private String paraQuien; // a quién se le pagó esto

    public GastoIndividual(String descripcion, double monto, String pagadoPor, String paraQuien, String rutaComprobante) {
        super(descripcion, monto, pagadoPor, rutaComprobante);
        this.paraQuien = paraQuien;
    }

    @Override
    public Map<String, Double> calcularDivision(List<String> participantes) {
        Map<String, Double> division = new HashMap<>();
        // solo uno (paraQuien) paga el 100% del gasto
        division.put(paraQuien, this.monto);
        return division;
    }
}