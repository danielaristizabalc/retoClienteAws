package com.co.pragma.web.clientes;

import co.com.pragma.model.Cliente;
import co.com.pragma.usecase.cliente.CrearClienteUseCase;
import com.co.pragma.web.clientes.comun.validadores.ValidadorCampos;
import com.co.pragma.web.clientes.dto.ClienteResponse;
import com.co.pragma.web.clientes.dto.CrearClienteRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.net.URI;

@Component
@RequiredArgsConstructor
public class ManejadorCliente {
    private final CrearClienteUseCase crearClienteUseCase;


    public Mono<ServerResponse> crearCliente(ServerRequest request) {
        return request.bodyToMono(CrearClienteRequest.class)
                .doOnNext(ValidadorCampos::ejecutar)
                .map(this::toDominio)
                .flatMap(crearClienteUseCase::ejecutar)
                .flatMap(this::crearRespuestaCreada);
    }


    private Cliente toDominio(CrearClienteRequest request) {
        return new Cliente(null, request.numeroIdentificacion(), request.nombre(), request.email());
    }

    private Mono<ServerResponse> crearRespuestaCreada(Cliente cliente) {
        ClienteResponse respuesta = new ClienteResponse(cliente.id(), cliente.numeroIdentificacion(), cliente.nombre(), cliente.email());

        return ServerResponse.created(URI.create("/clientes/" + cliente.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(respuesta);
    }

}
