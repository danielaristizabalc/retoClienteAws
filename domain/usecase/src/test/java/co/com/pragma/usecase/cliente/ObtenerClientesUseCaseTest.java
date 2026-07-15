package co.com.pragma.usecase.cliente;

import co.com.pragma.model.Cliente;
import co.com.pragma.puerto.PuertoObtenerClientes;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ObtenerClientesUseCaseTest {

    private static final Cliente CLIENTE_1 = new Cliente(1L, "123456789", "Ana Lopez", "ana.lopez@mail.com");
    private static final Cliente CLIENTE_2 = new Cliente(2L, "987654321", "Luis Perez", "luis.perez@mail.com");

    @Mock
    private PuertoObtenerClientes puertoObtenerClientes;

    @InjectMocks
    private ObtenerClientesUseCase obtenerClientesUseCase;

    @Nested
    class Ejecutar {

        @Test
        void shouldReturnClientesWhenRepositoryReturnsClientes() {
            when(puertoObtenerClientes.ejecutar()).thenReturn(Flux.just(CLIENTE_1, CLIENTE_2));

            StepVerifier.create(obtenerClientesUseCase.ejecutar())
                    .expectNext(CLIENTE_1)
                    .expectNext(CLIENTE_2)
                    .verifyComplete();

            verify(puertoObtenerClientes).ejecutar();
        }

        @Test
        void shouldPropagateErrorWhenRepositoryFails() {
            RuntimeException exception = new RuntimeException("database error");
            when(puertoObtenerClientes.ejecutar()).thenReturn(Flux.error(exception));

            StepVerifier.create(obtenerClientesUseCase.ejecutar())
                    .expectErrorMatches(error -> error == exception)
                    .verify();
        }

        @Test
        void shouldReturnCompleteWhenRepositoryReturnsEmptyFlux() {
            when(puertoObtenerClientes.ejecutar()).thenReturn(Flux.empty());

            StepVerifier.create(obtenerClientesUseCase.ejecutar())
                    .verifyComplete();
        }
    }
}