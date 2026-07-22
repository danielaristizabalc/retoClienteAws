package co.com.pragma.web.clientes;

import co.com.pragma.model.Cliente;
import co.com.pragma.usecase.cliente.CrearClienteUseCase;
import co.com.pragma.usecase.cliente.ObtenerClientesUseCase;
import co.com.pragma.web.clientes.dto.CrearClienteRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManejadorClienteTest {

    private static final String CLIENTES_PATH = "/clientes";
    private static final String HEALTH_PATH = "/health";
    private static final String NUMERO_IDENTIFICACION_1 = "123456789";
    private static final String NOMBRE_1 = "Ana Lopez";
    private static final String EMAIL_1 = "ana.lopez@mail.com";
    private static final String NUMERO_IDENTIFICACION_2 = "987654321";
    private static final String NOMBRE_2 = "Luis Perez";
    private static final String EMAIL_2 = "luis.perez@mail.com";

    @Mock
    private CrearClienteUseCase crearClienteUseCase;

    @Mock
    private ObtenerClientesUseCase obtenerClientesUseCase;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        try {
            Class.forName("co.com.pragma.web.clientes.comun.validadores.ValidadorCampos");
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("No se pudo inicializar el validador de campos", exception);
        }

        ManejadorCliente manejadorCliente = new ManejadorCliente(crearClienteUseCase, obtenerClientesUseCase);
        EnrutadorCliente enrutadorCliente = new EnrutadorCliente();
        ReflectionTestUtils.setField(enrutadorCliente, "crearCliente", CLIENTES_PATH);
        ReflectionTestUtils.setField(enrutadorCliente, "obtenerClientes", CLIENTES_PATH);
        ReflectionTestUtils.setField(enrutadorCliente, "salud", HEALTH_PATH);

        webTestClient = WebTestClient.bindToRouterFunction(enrutadorCliente.clienteRoutes(manejadorCliente)).build();
    }

    @Nested
    class CrearCliente {

        @Test
        void shouldReturnCreatedWhenRequestIsValid() {
            Cliente clienteCreado = new Cliente(1L, NUMERO_IDENTIFICACION_1, NOMBRE_1, EMAIL_1);
            when(crearClienteUseCase.ejecutar(any(Cliente.class))).thenReturn(Mono.just(clienteCreado));

            webTestClient.post()
                    .uri(CLIENTES_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(new CrearClienteRequest(NUMERO_IDENTIFICACION_1, NOMBRE_1, EMAIL_1))
                    .exchange()
                    .expectStatus().isCreated()
                    .expectHeader().valueEquals("Location", CLIENTES_PATH + "/1")
                    .expectBody()
                    .jsonPath("$.id").isEqualTo(1)
                    .jsonPath("$.numeroIdentificacion").isEqualTo(NUMERO_IDENTIFICACION_1)
                    .jsonPath("$.nombre").isEqualTo(NOMBRE_1)
                    .jsonPath("$.email").isEqualTo(EMAIL_1);

            verify(crearClienteUseCase).ejecutar(any(Cliente.class));
        }

        @Test
        void shouldReturnInternalServerErrorWhenRequestHasInvalidFields() {
            webTestClient.post()
                    .uri(CLIENTES_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue("""
                            {
                              "numeroIdentificacion": "",
                              "nombre": "",
                              "email": "correo-invalido"
                            }
                            """)
                    .exchange()
                    .expectStatus().is5xxServerError();

            verify(crearClienteUseCase, never()).ejecutar(any());
        }
    }

    @Nested
    class ObtenerClientes {

        @Test
        void shouldReturnOkWithClientesWhenUseCaseReturnsClientes() {
            when(obtenerClientesUseCase.ejecutar()).thenReturn(Flux.just(
                    new Cliente(1L, NUMERO_IDENTIFICACION_1, NOMBRE_1, EMAIL_1),
                    new Cliente(2L, NUMERO_IDENTIFICACION_2, NOMBRE_2, EMAIL_2)
            ));

            webTestClient.get()
                    .uri(CLIENTES_PATH)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$[0].id").isEqualTo(1)
                    .jsonPath("$[0].numeroIdentificacion").isEqualTo(NUMERO_IDENTIFICACION_1)
                    .jsonPath("$[1].id").isEqualTo(2)
                    .jsonPath("$[1].numeroIdentificacion").isEqualTo(NUMERO_IDENTIFICACION_2);

            verify(obtenerClientesUseCase).ejecutar();
        }

        @Test
        void shouldReturnOkWithEmptyArrayWhenUseCaseReturnsEmptyFlux() {
            when(obtenerClientesUseCase.ejecutar()).thenReturn(Flux.empty());

            webTestClient.get()
                    .uri(CLIENTES_PATH)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .json("[]");
        }

        @Test
        void shouldReturnInternalServerErrorWhenUseCaseFails() {
            when(obtenerClientesUseCase.ejecutar()).thenReturn(Flux.error(new RuntimeException("database error")));

            webTestClient.get()
                    .uri(CLIENTES_PATH)
                    .exchange()
                    .expectStatus().is5xxServerError();
        }
    }

    @Nested
    class Salud {

        @Test
        void shouldReturnOkWhenHealthEndpointIsCalled() {
            webTestClient.get()
                    .uri(HEALTH_PATH)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody().isEmpty();
        }
    }
}