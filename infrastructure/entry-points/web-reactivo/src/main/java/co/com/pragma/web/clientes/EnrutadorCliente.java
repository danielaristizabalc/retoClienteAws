package com.co.pragma.web.clientes;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import static org.springframework.web.reactive.function.server.RequestPredicates.POST;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

@Configuration
@RequiredArgsConstructor
public class EnrutadorCliente {

    @Value("${entradas.enrutador-web.crear-cliente}")
    private String crearCliente;


    @Bean
    public RouterFunction<ServerResponse> clienteRoutes(ManejadorCliente manejadorCliente) {
        return route(POST(crearCliente), manejadorCliente::crearCliente);
    }
}
