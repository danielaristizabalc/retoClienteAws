package co.com.pragma.usecase.cliente;

import co.com.pragma.model.Cliente;
import co.com.pragma.puerto.PuertoCrearCliente;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;


@RequiredArgsConstructor
public class CrearClienteUseCase {

    private final PuertoCrearCliente puertoCrearCliente;

    public Mono<Cliente> ejecutar(Cliente cliente) {
        return puertoCrearCliente.ejecutar(cliente);
    }
}