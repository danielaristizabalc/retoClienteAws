package co.com.pragma.r2dbc.adaptadores;

import co.com.pragma.model.Cliente;
import co.com.pragma.excepciones.ExcepcionDeValidacion;
import co.com.pragma.excepciones.mensajes.ErroresValidacion;
import co.com.pragma.r2dbc.mapeadores.ClienteMapper;
import co.com.pragma.r2dbc.modelos.EntidadCliente;
import co.com.pragma.r2dbc.repositorios.ClienteRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdaptadorCrearClienteTest {

    private static final String NUMERO_IDENTIFICACION = "123456789";
    private static final String NOMBRE = "Ana Lopez";
    private static final String EMAIL = "ana.lopez@mail.com";

    @Mock
    private ClienteRepository clienteRepository;

    private AdaptadorCrearCliente clienteR2dbcAdapter;

    @BeforeEach
    void setUp() {
        clienteR2dbcAdapter = new AdaptadorCrearCliente(clienteRepository, new ClienteMapper());
    }

    @Nested
    class Guardar {

        @Test
        void shouldReturnSavedClienteWhenRepositorySavesSuccessfully() {
            Cliente cliente = new Cliente(null, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            EntidadCliente entidadCliente = new EntidadCliente(1L, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            EntidadCliente clientePersistible = new EntidadCliente(null, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            when(clienteRepository.save(clientePersistible)).thenReturn(Mono.just(entidadCliente));

            StepVerifier.create(clienteR2dbcAdapter.ejecutar(cliente))
                    .expectNext(new Cliente(1L, NUMERO_IDENTIFICACION, NOMBRE, EMAIL))
                    .verifyComplete();

            verify(clienteRepository).save(clientePersistible);
        }

        @Test
        void shouldPropagateErrorWhenRepositoryFails() {
            Cliente cliente = new Cliente(null, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            EntidadCliente clientePersistible = new EntidadCliente(null, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            RuntimeException exception = new RuntimeException("database error");
            when(clienteRepository.save(clientePersistible)).thenReturn(Mono.error(exception));

            StepVerifier.create(clienteR2dbcAdapter.ejecutar(cliente))
                .expectErrorMatches(error -> error instanceof ExcepcionDeValidacion
                    && ErroresValidacion.ERROR_BASE_DE_DATOS.getMensaje().equals(error.getMessage())
                    && ErroresValidacion.ERROR_BASE_DE_DATOS.getCodigo().equals(((ExcepcionDeValidacion) error).getCodigo()))
                    .verify();
        }

        @Test
        void shouldReturnErrorWhenClienteIsNull() {
            assertThrows(NullPointerException.class, () -> clienteR2dbcAdapter.ejecutar(null));
        }
    }
}