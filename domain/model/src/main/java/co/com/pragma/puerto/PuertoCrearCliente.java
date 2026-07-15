package co.com.pragma.puerto;

import co.com.pragma.model.Cliente;
import reactor.core.publisher.Mono;

public interface PuertoCrearCliente {
    Mono<Cliente> ejecutar(Cliente cliente);
}