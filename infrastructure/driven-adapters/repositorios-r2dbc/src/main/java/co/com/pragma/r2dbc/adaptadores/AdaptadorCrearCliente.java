package co.com.pragma.r2dbc.adaptadores;

import co.com.pragma.model.Cliente;
import co.com.pragma.puerto.PuertoCrearCliente;
import co.com.pragma.r2dbc.errores.TraductorErrorBaseDeDatos;
import co.com.pragma.r2dbc.mapeadores.ClienteMapper;
import co.com.pragma.r2dbc.repositorios.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
@RequiredArgsConstructor
public class AdaptadorCrearCliente implements PuertoCrearCliente {

    private final ClienteRepository clienteRepository;
    private final ClienteMapper mapper;


    @Override
    public Mono<Cliente> ejecutar(Cliente cliente) {
        return Mono.just(mapper.toEntidad(cliente))
                .flatMap(clienteRepository::save)
                .map(mapper::toDominio)
                .onErrorMap(TraductorErrorBaseDeDatos::traducir);
    }
}