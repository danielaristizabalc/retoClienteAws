package co.com.pragma.puerto;

import co.com.pragma.model.Cliente;
import reactor.core.publisher.Flux;

public interface PuertoObtenerClientes {
    Flux<Cliente> ejecutar();
}