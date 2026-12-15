package servidor;

import modelo.Evento;
import persistencia.GestorArchivos;
import java.net.ServerSocket;
import java.net.Socket;

public class ServidorWeb {
    public static void main(String[] args) throws Exception {
        GestorArchivos.inicializarCarpetas();
        Evento evento = GestorArchivos.cargarEvento("Gestor de gastos");

        int puerto = 8080;
        ServerSocket servidor = new ServerSocket(puerto);
        System.out.println("Servidor corriendo en http://localhost:" + puerto);

        while (true) {
            // espera a que entre alguien desde el navegador 
            Socket cliente = servidor.accept();
            
            // lanza un hilo manual por cada petición http
            Thread hiloCliente = new Thread(new ManejadorCliente(cliente, evento));
            hiloCliente.start();
        }
    }
}