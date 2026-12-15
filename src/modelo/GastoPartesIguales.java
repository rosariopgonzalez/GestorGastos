package modelo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GastoPartesIguales extends Gasto {
    private List<String> excluidos;

    public GastoPartesIguales(String descripcion, double monto, String pagadoPor, String rutaComprobante, List<String> excluidos) {
        super(descripcion, monto, pagadoPor, rutaComprobante);
        this.excluidos = (excluidos != null) ? excluidos : new ArrayList<>();
    }

    @Override
    public Map<String, Double> calcularDivision(List<String> participantes) {
        Map<String, Double> division = new HashMap<>();
        
        // arma la lista solo con los no exceptuados
        List<String> activos = new ArrayList<>();
        for (String p : participantes) {
            if (!excluidos.contains(p)) {
                activos.add(p);
            }
        }

        if (activos.isEmpty()) return division;

        double porPersona = this.monto / activos.size();
        for (String p : activos) {
            division.put(p, porPersona);
        }
        return division;
    }

    public List<String> getExcluidos() { return excluidos; }
}