package co.com.pragma.usecase.cliente;

import co.com.pragma.model.Cliente;
import co.com.pragma.puerto.PuertoCrearCliente;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrearClienteUseCaseTest {

    private static final String NUMERO_IDENTIFICACION = "123456789";
    private static final String NOMBRE = "Ana Lopez";
    private static final String EMAIL = "ana.lopez@mail.com";

    @Mock
    private PuertoCrearCliente puertoCrearCliente;

    @InjectMocks
    private CrearClienteUseCase crearClienteUseCase;

    @Nested
    class CrearCliente {

        @Test
        void shouldReturnSavedClienteWhenRepositorySavesSuccessfully() {
            Cliente cliente = new Cliente(null, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            Cliente clienteGuardado = new Cliente(1L, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            when(puertoCrearCliente.ejecutar(cliente)).thenReturn(Mono.just(clienteGuardado));

            StepVerifier.create(crearClienteUseCase.ejecutar(cliente))
                    .expectNext(clienteGuardado)
                    .verifyComplete();

            verify(puertoCrearCliente).ejecutar(cliente);
        }

        @Test
        void shouldPropagateErrorWhenRepositoryFails() {
            Cliente cliente = new Cliente(null, NUMERO_IDENTIFICACION, NOMBRE, EMAIL);
            RuntimeException exception = new RuntimeException("database error");
            when(puertoCrearCliente.ejecutar(cliente)).thenReturn(Mono.error(exception));

            StepVerifier.create(crearClienteUseCase.ejecutar(cliente))
                    .expectErrorMatches(error -> error == exception)
                    .verify();
        }

        @Test
        void shouldReturnErrorWhenClienteIsNull() {
            StepVerifier.create(crearClienteUseCase.ejecutar(null))
                    .expectErrorMatches(error -> error instanceof IllegalArgumentException
                            && "El cliente es obligatorio".equals(error.getMessage()))
                    .verify();
        }
    }
}