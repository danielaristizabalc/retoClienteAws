package co.com.pragma.usecase.cliente;

import co.com.pragma.model.Cliente;
import co.com.pragma.puerto.PuertoObtenerClientes;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@RequiredArgsConstructor
public class ObtenerClientesUseCase {

    private final PuertoObtenerClientes puertoObtenerClientes;

    public Flux<Cliente> ejecutar() {
        return puertoObtenerClientes.ejecutar();
    }
}