package servidor;

import modelo.*;
import persistencia.GestorArchivos;
import java.io.*;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class ManejadorCliente implements Runnable {
    private Socket socket;
    private Evento evento;

    public ManejadorCliente(Socket socket, Evento evento) {
        this.socket = socket;
        this.evento = evento;
    }

    @Override
    public void run() {
        try {
            InputStream input = socket.getInputStream();
            OutputStream output = socket.getOutputStream();

            String rawHeaders = leerHeaders(input);
            if (rawHeaders.isEmpty()) {
                socket.close();
                return;
            }

            String[] lineas = rawHeaders.split("\r\n");
            String primeraLinea = lineas[0];
            String[] partesPeticion = primeraLinea.split(" ");
            String metodo = partesPeticion[0];
            String ruta = partesPeticion[1];

            int contentLength = 0;
            String contentType = "";
            for (String linea : lineas) {
                if (linea.toLowerCase().startsWith("content-length:")) {
                    contentLength = Integer.parseInt(linea.split(":")[1].trim());
                } else if (linea.toLowerCase().startsWith("content-type:")) {
                    contentType = linea.split(":", 2)[1].trim();
                }
            }

            byte[] bodyBytes = new byte[contentLength];
            int totalLeido = 0;
            while (totalLeido < contentLength) {
                int leido = input.read(bodyBytes, totalLeido, contentLength - totalLeido);
                if (leido == -1) break;
                totalLeido += leido;
            }

            // para ver comprobante en disco
            if (metodo.equals("GET") && ruta.startsWith("/datos/comprobantes/")) {
                servirArchivoComprobante(ruta.substring(1), output);
                socket.close();
                return;
            }

            // procesa formularios POST
            if (metodo.equals("POST")) {
                if (ruta.equals("/participante")) {
                    Map<String, String> params = parsearFormUrlEncoded(new String(bodyBytes, StandardCharsets.UTF_8));
                    String nombre = params.get("nombre");
                    if (nombre != null && !nombre.trim().isEmpty()) {
                        evento.agregarParticipante(nombre.trim());
                        GestorArchivos.guardarEvento(evento);
                    }
                } else if (ruta.equals("/exportar")) {
                    GestorArchivos.exportarResumenTXT(evento);
                } else if (ruta.equals("/gasto")) {
                    procesarNuevoGastoMultipart(bodyBytes, contentType);
                    GestorArchivos.guardarEvento(evento);
                }

                String redirect = "HTTP/1.1 303 See Other\r\nLocation: /\r\n\r\n";
                output.write(redirect.getBytes(StandardCharsets.UTF_8));
                output.flush();
                socket.close();
                return;
            }

            // muestra la pag principal
            String html = renderizarPlantilla();
            byte[] htmlBytes = html.getBytes(StandardCharsets.UTF_8);

            String respuestaHTTP = "HTTP/1.1 200 OK\r\n" +
                                   "Content-Type: text/html; charset=UTF-8\r\n" +
                                   "Content-Length: " + htmlBytes.length + "\r\n\r\n";

            output.write(respuestaHTTP.getBytes(StandardCharsets.UTF_8));
            output.write(htmlBytes);
            output.flush();
            socket.close();

        } catch (Exception e) {
            System.out.println("Error atendiendo cliente: " + e.getMessage());
        }
    }

    private String leerHeaders(InputStream input) throws IOException {
        ByteArrayOutputStream headerBytes = new ByteArrayOutputStream();
        int b, prev1 = -1, prev2 = -1, prev3 = -1;
        while ((b = input.read()) != -1) {
            headerBytes.write(b);
            if (prev3 == '\r' && prev2 == '\n' && prev1 == '\r' && b == '\n') {
                break;
            }
            prev3 = prev2;
            prev2 = prev1;
            prev1 = b;
        }
        return headerBytes.toString(StandardCharsets.UTF_8);
    }

    private String renderizarPlantilla() throws IOException {
        String plantilla = Files.readString(Path.of("datos/plantilla.html"), StandardCharsets.UTF_8);

        // hace los balances
        StringBuilder sbBalances = new StringBuilder();
        Map<String, Double> balances = evento.calcularBalances();
        if (balances.isEmpty()) {
            sbBalances.append(" ");
        } else {
            for (Map.Entry<String, Double> entry : balances.entrySet()) {
                double val = entry.getValue();
                String clase = val >= 0 ? "positivo" : "negativo";
                String textoMonto = val >= 0 ? "+$" + String.format("%.2f", val) + " (le deben)" 
                                             : "-$" + String.format("%.2f", Math.abs(val)) + " (debe)";
                sbBalances.append("<div class='balance-item'><span>")
                          .append(entry.getKey())
                          .append("</span><span class='").append(clase).append("'>")
                          .append(textoMonto)
                          .append("</span></div>");
            }
        }

        // maneja las transferencias (quien le debe a quien)
        StringBuilder sbTransferencias = new StringBuilder();
        List<String> transferencias = evento.calcularTransferencias();
        if (transferencias.isEmpty()) {
            sbTransferencias.append("<p style='color:#64748b; font-size:0.85rem;'>No hay deudas pendientes.</p>");
        } else {
            for (String t : transferencias) {
                sbTransferencias.append("<div style='padding: 8px 10px; background: #eff6ff; border-radius: 6px; margin-bottom: 6px; font-size: 0.9rem;'>")
                                .append(t).append("</div>");
            }
        }

        // 3. opciones de participantes y checkboxes de excluido
        StringBuilder sbOpciones = new StringBuilder();
        StringBuilder sbCheckboxes = new StringBuilder();
        for (String p : evento.getParticipantes()) {
            sbOpciones.append("<option value='").append(p).append("'>").append(p).append("</option>");
            sbCheckboxes.append("<label style='display:inline-flex; align-items:center; gap:5px; font-weight:normal; color:var(--text); cursor:pointer;'>")
                        .append("<input type='checkbox' name='excluir' value='").append(p).append("' style='width:auto;'> ")
                        .append(p).append("</label>");
        }

        // historial de gastos cargados
        StringBuilder sbGastos = new StringBuilder();
        List<Gasto> gastos = evento.getGastos();
        if (gastos.isEmpty()) {
            sbGastos.append("<p style='color:#64748b; font-size:0.9rem;'>Todavía no hay gastos cargados.</p>");
        } else {
            for (Gasto g : gastos) {
                String tipoBadge = (g instanceof GastoPartesIguales) ? "Partes iguales" : "Individual";
                sbGastos.append("<div class='gasto-row'><div><strong>")
                        .append(g.getDescripcion())
                        .append("</strong> <span class='badge'>").append(tipoBadge).append("</span>")
                        .append("<div style='font-size:0.85rem; color:#64748b;'>Pagó: ").append(g.getPagadoPor());
                
                if (g instanceof GastoPartesIguales) {
                    List<String> exc = ((GastoPartesIguales) g).getExcluidos();
                    if (!exc.isEmpty()) {
                        sbGastos.append(" · Exceptuados: ").append(String.join(", ", exc));
                    }
                }

                if (g.getRutaComprobante() != null && !g.getRutaComprobante().isEmpty()) {
                    sbGastos.append(" · <a class='link-ticket' href='/").append(g.getRutaComprobante())
                            .append("' target='_blank'>📎 Ver comprobante</a>");
                }
                sbGastos.append("</div></div><div style='font-weight:700; font-size:1.05rem;'>$")
                        .append(String.format("%.2f", g.getMonto()))
                        .append("</div></div>");
            }
        }

        return plantilla
                .replace("{{TITULO}}", evento.getNombre())
                .replace("{{BALANCES}}", sbBalances.toString())
                .replace("{{TRANSFERENCIAS}}", sbTransferencias.toString())
                .replace("{{OPCIONES_PARTICIPANTES}}", sbOpciones.toString())
                .replace("{{CHECKBOXES_EXCLUIDOS}}", sbCheckboxes.toString())
                .replace("{{LISTA_GASTOS}}", sbGastos.toString());
    }

    private Map<String, String> parsearFormUrlEncoded(String body) {
        Map<String, String> map = new HashMap<>();
        for (String par : body.split("&")) {
            String[] kv = par.split("=", 2);
            if (kv.length == 2) {
                String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
                String v = URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private void procesarNuevoGastoMultipart(byte[] bodyBytes, String contentType) {
        String boundary = "--" + contentType.split("boundary=")[1];
        String cuerpoTexto = new String(bodyBytes, StandardCharsets.ISO_8859_1);
        String[] partes = cuerpoTexto.split(boundary);

        Map<String, String> campos = new HashMap<>();
        List<String> excluidos = new ArrayList<>();
        String rutaComprobante = "";

        for (String parte : partes) {
            if (!parte.contains("Content-Disposition:")) continue;

            int finHeaders = parte.indexOf("\r\n\r\n");
            if (finHeaders == -1) continue;

            String headersParte = parte.substring(0, finHeaders);
            String contenidoParte = parte.substring(finHeaders + 4);
            if (contenidoParte.endsWith("\r\n")) {
                contenidoParte = contenidoParte.substring(0, contenidoParte.length() - 2);
            }

            String nombreCampo = extraerAtributo(headersParte, "name");
            String nombreArchivo = extraerAtributo(headersParte, "filename");

            if (nombreArchivo != null && !nombreArchivo.isEmpty()) {
                byte[] archivoBytes = contenidoParte.getBytes(StandardCharsets.ISO_8859_1);
                String nombreLimpio = new File(nombreArchivo).getName().replaceAll("[^a-zA-Z0-9._-]", "_");
                rutaComprobante = GestorArchivos.guardarComprobante(nombreLimpio, archivoBytes);
            } else if (nombreCampo != null) {
                String valorUTF8 = new String(contenidoParte.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
                if (nombreCampo.equals("excluir")) {
                    excluidos.add(valorUTF8);
                } else {
                    campos.put(nombreCampo, valorUTF8);
                }
            }
        }

        String desc = campos.getOrDefault("descripcion", "Gasto");
        double monto = Double.parseDouble(campos.getOrDefault("monto", "0"));
        String pagadoPor = campos.get("pagadoPor");
        String tipo = campos.getOrDefault("tipoGasto", "IGUALES");
        String paraQuien = campos.get("paraQuien");

        if (pagadoPor != null && monto > 0) {
            Gasto nuevoGasto;
            if (tipo.equals("INDIVIDUAL") && paraQuien != null) {
                nuevoGasto = new GastoIndividual(desc, monto, pagadoPor, paraQuien, rutaComprobante);
            } else {
                nuevoGasto = new GastoPartesIguales(desc, monto, pagadoPor, rutaComprobante, excluidos);
            }
            evento.agregarGasto(nuevoGasto);
        }
    }

    private String extraerAtributo(String header, String atributo) {
        String buscar = atributo + "=\"";
        int inicio = header.indexOf(buscar);
        if (inicio == -1) return null;
        inicio += buscar.length();
        int fin = header.indexOf("\"", inicio);
        return (fin != -1) ? header.substring(inicio, fin) : null;
    }

    private void servirArchivoComprobante(String rutaRelativa, OutputStream output) throws IOException {
        File archivo = new File(rutaRelativa);
        if (!archivo.exists()) {
            String notFound = "HTTP/1.1 404 Not Found\r\n\r\nArchivo no encontrado";
            output.write(notFound.getBytes(StandardCharsets.UTF_8));
            return;
        }
        String mime = rutaRelativa.endsWith(".pdf") ? "application/pdf" : "image/jpeg";
        byte[] bytes = Files.readAllBytes(archivo.toPath());
        String header = "HTTP/1.1 200 OK\r\nContent-Type: " + mime + "\r\nContent-Length: " + bytes.length + "\r\n\r\n";
        output.write(header.getBytes(StandardCharsets.UTF_8));
        output.write(bytes);
        output.flush();
    }
}