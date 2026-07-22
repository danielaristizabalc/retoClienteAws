package co.com.pragma.web.clientes;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import static org.springframework.web.reactive.function.server.RequestPredicates.GET;
import static org.springframework.web.reactive.function.server.RequestPredicates.POST;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

@Configuration
@RequiredArgsConstructor
public class EnrutadorCliente {

    @Value("${entradas.enrutador-web.crear-cliente}")
    private String crearCliente;

    @Value("${entradas.enrutador-web.obtener-clientes}")
    private String obtenerClientes;

    @Value("${entradas.enrutador-web.salud}")
    private String salud;


    @Bean
    public RouterFunction<ServerResponse> clienteRoutes(ManejadorCliente manejadorCliente) {
        return route(POST(crearCliente), manejadorCliente::crearCliente)
                .andRoute(GET(obtenerClientes), manejadorCliente::obtenerClientes)
                .andRoute(GET(salud), manejadorCliente::salud);
    }
}
