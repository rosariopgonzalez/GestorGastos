package persistencia;

import modelo.Evento;
import java.io.*;
import java.util.Map;

public class GestorArchivos {
    private static final String CARPETA_DATOS = "datos";
    private static final String ARCHIVO_SERIALIZADO = "datos/evento.dat";
    private static final String CARPETA_COMPROBANTES = "datos/comprobantes";

    public static void inicializarCarpetas() {
        new File(CARPETA_COMPROBANTES).mkdirs();
    }

    // guarda el evento completo
    public static synchronized void guardarEvento(Evento evento) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(ARCHIVO_SERIALIZADO))) {
            oos.writeObject(evento);
        } catch (IOException e) {
            System.out.println("Error al serializar: " + e.getMessage());
        }
    }

    // recupera el evento al prender el servidor
    public static Evento cargarEvento(String nombrePorDefecto) {
        File archivo = new File(ARCHIVO_SERIALIZADO);
        if (!archivo.exists()) return new Evento(nombrePorDefecto);

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(archivo))) {
            return (Evento) ois.readObject();
        } catch (Exception e) {
            return new Evento(nombrePorDefecto);
        }
    }

    // guarda los comprobantes subidos
    public static String guardarComprobante(String nombreArchivo, byte[] contenido) {
        String rutaDestino = CARPETA_COMPROBANTES + "/" + System.currentTimeMillis() + "_" + nombreArchivo;
        try (FileOutputStream fos = new FileOutputStream(rutaDestino)) {
            fos.write(contenido);
            return rutaDestino;
        } catch (IOException e) {
            System.out.println("Error guardando comprobante: " + e.getMessage());
            return "";
        }
    }

    // exporta resumen
    public static void exportarResumenTXT(Evento evento) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(CARPETA_DATOS + "/resumen_final.txt"))) {
            writer.write("=== RESUMEN DE GASTOS: " + evento.getNombre() + " ===\n\n");
            for (Map.Entry<String, Double> entry : evento.calcularBalances().entrySet()) {
                writer.write(entry.getKey() + ": $" + String.format("%.2f", entry.getValue()) + "\n");
            }
        } catch (IOException e) {
            System.out.println("Error exportando TXT: " + e.getMessage());
        }
    }
}