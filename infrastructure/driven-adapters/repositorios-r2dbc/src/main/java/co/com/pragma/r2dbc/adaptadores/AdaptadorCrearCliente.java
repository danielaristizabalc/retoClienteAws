package co.com.pragma.r2dbc.adaptadores;

import co.com.pragma.model.Cliente;
import co.com.pragma.puerto.PuertoCrearCliente;
import co.com.pragma.r2dbc.errores.TraductorErrorBaseDeDatos;
import co.com.pragma.r2dbc.mapeadores.ClienteMapper;
import co.com.pragma.r2dbc.repositorios.ClienteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
@RequiredArgsConstructor
@Slf4j
public class AdaptadorCrearCliente implements PuertoCrearCliente {

    private final ClienteRepository clienteRepository;
    private final ClienteMapper mapper;


    @Override
    public Mono<Cliente> ejecutar(Cliente cliente) {
        log.info("AdaptadorCrearCliente.ejecutar");
        return Mono.just(mapper.toEntidad(cliente))
                .flatMap(clienteRepository::save)
                .map(mapper::toDominio)
                .doOnNext(cliente1 -> log.info("Insert base de datos: "+ cliente1))
                .onErrorMap(TraductorErrorBaseDeDatos::traducir);
    }
}