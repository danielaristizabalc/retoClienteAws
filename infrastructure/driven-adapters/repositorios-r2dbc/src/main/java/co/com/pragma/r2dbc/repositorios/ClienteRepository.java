package co.com.pragma.r2dbc.repositorios;

import co.com.pragma.r2dbc.modelos.EntidadCliente;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface ClienteRepository extends ReactiveCrudRepository<EntidadCliente, Long> {
}