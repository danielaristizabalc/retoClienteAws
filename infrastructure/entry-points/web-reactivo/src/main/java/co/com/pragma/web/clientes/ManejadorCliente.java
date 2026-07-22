package co.com.pragma.web.clientes;

import co.com.pragma.model.Cliente;
import co.com.pragma.usecase.cliente.CrearClienteUseCase;
import co.com.pragma.usecase.cliente.ObtenerClientesUseCase;
import co.com.pragma.web.clientes.comun.validadores.ValidadorCampos;
import co.com.pragma.web.clientes.dto.ClienteResponse;
import co.com.pragma.web.clientes.dto.CrearClienteRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class ManejadorCliente {
    private final CrearClienteUseCase crearClienteUseCase;
    private final ObtenerClientesUseCase obtenerClientesUseCase;


    public Mono<ServerResponse> crearCliente(ServerRequest request) {
        return request.bodyToMono(CrearClienteRequest.class)
                .doOnNext(ValidadorCampos::ejecutar)
                .map(this::toDominio)
                .flatMap(crearClienteUseCase::ejecutar)
                .flatMap(this::crearRespuestaCreada);
    }

    public Mono<ServerResponse> obtenerClientes(ServerRequest request) {
        Objects.requireNonNull(request, "La solicitud es obligatoria");

        return ServerResponse.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(obtenerClientesUseCase.ejecutar().map(this::toRespuesta), ClienteResponse.class);
    }

    public Mono<ServerResponse> salud(ServerRequest request) {
        Objects.requireNonNull(request, "La solicitud es obligatoria");

        return ServerResponse.status(HttpStatus.OK).build();
    }


    private Cliente toDominio(CrearClienteRequest request) {
        return new Cliente(null, request.numeroIdentificacion(), request.nombre(), request.email());
    }

    private ClienteResponse toRespuesta(Cliente cliente) {
        return new ClienteResponse(cliente.id(), cliente.numeroIdentificacion(), cliente.nombre(), cliente.email());
    }

    private Mono<ServerResponse> crearRespuestaCreada(Cliente cliente) {
        ClienteResponse respuesta = toRespuesta(cliente);

        return ServerResponse.created(URI.create("/clientes/" + cliente.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(respuesta);
    }

}
