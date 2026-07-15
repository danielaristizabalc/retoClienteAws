package co.com.pragma.r2dbc.adaptadores;

import co.com.pragma.excepciones.ExcepcionDeValidacion;
import co.com.pragma.excepciones.mensajes.ErroresValidacion;
import co.com.pragma.model.Cliente;
import co.com.pragma.r2dbc.mapeadores.ClienteMapper;
import co.com.pragma.r2dbc.modelos.EntidadCliente;
import co.com.pragma.r2dbc.repositorios.ClienteRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdaptadorObtenerClientesTest {

    private static final EntidadCliente ENTIDAD_1 = new EntidadCliente(1L, "123456789", "Ana Lopez", "ana.lopez@mail.com");
    private static final EntidadCliente ENTIDAD_2 = new EntidadCliente(2L, "987654321", "Luis Perez", "luis.perez@mail.com");
    private static final Cliente CLIENTE_1 = new Cliente(1L, "123456789", "Ana Lopez", "ana.lopez@mail.com");
    private static final Cliente CLIENTE_2 = new Cliente(2L, "987654321", "Luis Perez", "luis.perez@mail.com");

    @Mock
    private ClienteRepository clienteRepository;

    private AdaptadorObtenerClientes adaptadorObtenerClientes;

    @BeforeEach
    void setUp() {
        adaptadorObtenerClientes = new AdaptadorObtenerClientes(clienteRepository, new ClienteMapper());
    }

    @Nested
    class Ejecutar {

        @Test
        void shouldReturnClientesWhenRepositoryReturnsClientes() {
            when(clienteRepository.findAll()).thenReturn(Flux.just(ENTIDAD_1, ENTIDAD_2));

            StepVerifier.create(adaptadorObtenerClientes.ejecutar())
                    .expectNext(CLIENTE_1)
                    .expectNext(CLIENTE_2)
                    .verifyComplete();

            verify(clienteRepository).findAll();
        }

        @Test
        void shouldPropagateErrorWhenRepositoryFails() {
            RuntimeException exception = new RuntimeException("database error");
            when(clienteRepository.findAll()).thenReturn(Flux.error(exception));

            StepVerifier.create(adaptadorObtenerClientes.ejecutar())
                    .expectErrorMatches(error -> error instanceof ExcepcionDeValidacion
                            && ErroresValidacion.ERROR_BASE_DE_DATOS.getMensaje().equals(error.getMessage())
                            && ErroresValidacion.ERROR_BASE_DE_DATOS.getCodigo().equals(((ExcepcionDeValidacion) error).getCodigo()))
                    .verify();
        }

        @Test
        void shouldReturnCompleteWhenRepositoryReturnsEmptyFlux() {
            when(clienteRepository.findAll()).thenReturn(Flux.empty());

            StepVerifier.create(adaptadorObtenerClientes.ejecutar())
                    .verifyComplete();
        }
    }
}