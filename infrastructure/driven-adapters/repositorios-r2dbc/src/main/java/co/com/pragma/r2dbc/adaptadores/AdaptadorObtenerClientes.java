package co.com.pragma.r2dbc.adaptadores;

import co.com.pragma.model.Cliente;
import co.com.pragma.puerto.PuertoObtenerClientes;
import co.com.pragma.r2dbc.errores.TraductorErrorBaseDeDatos;
import co.com.pragma.r2dbc.mapeadores.ClienteMapper;
import co.com.pragma.r2dbc.repositorios.ClienteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

@Repository
@RequiredArgsConstructor
@Slf4j
public class AdaptadorObtenerClientes implements PuertoObtenerClientes {

    private final ClienteRepository clienteRepository;
    private final ClienteMapper mapper;

    @Override
    public Flux<Cliente> ejecutar() {
        log.info("AdaptadorObtenerClientes.ejecutar");
        return clienteRepository.findAll()
                .map(mapper::toDominio)
                .doOnNext(cliente -> log.info("" + cliente))
                .onErrorMap(TraductorErrorBaseDeDatos::traducir);
    }
}