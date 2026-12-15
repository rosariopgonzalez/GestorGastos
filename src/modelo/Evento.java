package modelo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Evento implements Serializable {
    private String nombre;
    private List<String> participantes;
    private List<Gasto> gastos;

    public Evento(String nombre) {
        this.nombre = nombre;
        this.participantes = new ArrayList<>();
        this.gastos = new ArrayList<>();
    }

    public synchronized void agregarGasto(Gasto g) {
        gastos.add(g);
    }

    public synchronized void agregarParticipante(String nombre) {
        if (!participantes.contains(nombre)) {
            participantes.add(nombre);
        }
    }

    public synchronized Map<String, Double> calcularBalances() {
        Map<String, Double> balances = new HashMap<>();
        for (String p : participantes) balances.put(p, 0.0);

        for (Gasto g : gastos) {
            balances.put(g.getPagadoPor(), balances.getOrDefault(g.getPagadoPor(), 0.0) + g.getMonto());

            Map<String, Double> division = g.calcularDivision(participantes);
            for (Map.Entry<String, Double> entry : division.entrySet()) {
                String persona = entry.getKey();
                double deuda = entry.getValue();
                balances.put(persona, balances.getOrDefault(persona, 0.0) - deuda);
            }
        }
        return balances;
    }

    public synchronized List<String> calcularTransferencias() {
        List<String> transferencias = new ArrayList<>();
        Map<String, Double> balances = calcularBalances();

        List<String> deudores = new ArrayList<>();
        List<Double> montosDeuda = new ArrayList<>();
        List<String> acreedores = new ArrayList<>();
        List<Double> montosACobrar = new ArrayList<>();

        for (Map.Entry<String, Double> entry : balances.entrySet()) {
            double saldo = Math.round(entry.getValue() * 100.0) / 100.0;
            if (saldo < -0.01) {
                deudores.add(entry.getKey());
                montosDeuda.add(Math.abs(saldo));
            } else if (saldo > 0.01) {
                acreedores.add(entry.getKey());
                montosACobrar.add(saldo);
            }
        }

        int i = 0, j = 0;
        while (i < deudores.size() && j < acreedores.size()) {
            double deuda = montosDeuda.get(i);
            double cobrar = montosACobrar.get(j);
            double pago = Math.min(deuda, cobrar);

            transferencias.add("👉 <b>" + deudores.get(i) + "</b> le debe transferir <b>$" +
                    String.format("%.2f", pago) + "</b> a <b>" + acreedores.get(j) + "</b>");

            montosDeuda.set(i, deuda - pago);
            montosACobrar.set(j, cobrar - pago);

            if (montosDeuda.get(i) < 0.01) i++;
            if (montosACobrar.get(j) < 0.01) j++;
        }

        return transferencias;
    }

    public String getNombre() { return nombre; }
    public List<String> getParticipantes() { return participantes; }
    public List<Gasto> getGastos() { return gastos; }
}