package co.com.pragma.web.clientes.comun.manejoerrores;

import co.com.pragma.excepciones.ExcepcionDeValidacion;
import co.com.pragma.web.clientes.comun.ApiRespuesta;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.core.codec.DecodingException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ReactiveHttpOutputMessage;
import org.springframework.http.codec.HttpMessageWriter;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserter;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;
import tools.jackson.databind.exc.InvalidFormatException;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

@Slf4j
@Component
@Order(-2)
public class ManejadorExcepcionesGlobal implements WebExceptionHandler {
    private final ServerCodecConfigurer codificadordeConfiguracion;
    private static final long TIEMPO_AGOTADO_RESPUESTA = 15;
    private static final String TITULO_ERROR_RESPUESTA = "Error en la peticion";

    public ManejadorExcepcionesGlobal(ServerCodecConfigurer codificadordeConfiguracion) {
        this.codificadordeConfiguracion = codificadordeConfiguracion;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange intercambio, Throwable ex) {
        log.debug("[GlobalErrorWebExceptionHandler] Error en la peticion", ex);
        ApiRespuesta<Object> cuerpoRespuesta = construirCuerpoRespuesta(ex);
        HttpStatus estado = resolverEstado(ex);

        intercambio.getResponse().setStatusCode(estado);
        return escribirRespuesta(intercambio, cuerpoRespuesta, ex);
    }

    private ApiRespuesta<Object> construirCuerpoRespuesta(Throwable ex) {
        return ApiRespuesta.builder()
                .titulo(TITULO_ERROR_RESPUESTA)
                .detalle(mapMensaje(ex))
                .codigo(determinarCodigoError(ex))
            .fecha(ZonedDateTime.now(ZoneOffset.UTC))
                .build();
    }

    private String determinarCodigoError(Throwable ex) {
        if (ex instanceof ExcepcionDeValidacion excepcionDeValidacion) {
            return excepcionDeValidacion.getCodigo();
        }
        else if (ex instanceof ServerWebInputException || ex instanceof DecodingException || ex instanceof InvalidFormatException) {
            return "BAD_REQUEST";
        }
        return "INTERNAL_SERVER_ERROR";
    }

    private HttpStatus resolverEstado(Throwable ex) {
        return statusResolvers.getOrDefault(ex.getClass(), e -> HttpStatus.INTERNAL_SERVER_ERROR).apply(ex);
    }

    private final Map<Class<? extends Throwable>, Function<Throwable, HttpStatus>> statusResolvers = Map.ofEntries(
            Map.entry(ExcepcionDeValidacion.class, ex -> HttpStatus.BAD_REQUEST),
            Map.entry(ServerWebInputException.class, ex -> HttpStatus.BAD_REQUEST)
    );

    private String mapMensaje(Throwable ex) {
        if (ex instanceof ServerWebInputException || ex instanceof DecodingException || ex instanceof InvalidFormatException) {
            return "El cuerpo de la peticion es invalido o no puede ser procesado";
        }
        return ex.getMessage();
    }

    protected Mono<Void> escribirRespuesta(ServerWebExchange exchange, ApiRespuesta<Object> apiRespuesta, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();

        if (response.isCommitted()) {
            log.warn("[GlobalErrorWebExceptionHandler] Respuesta confirmada previamente: {}", ex.getMessage());
            return Mono.error(ex);
        }

        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        BodyInserter<Object, ReactiveHttpOutputMessage> inserter = BodyInserters.fromValue(apiRespuesta);

        return inserter.insert(response, new BodyInserter.Context() {
                    @Override
                    public List<HttpMessageWriter<?>> messageWriters() {
                        return codificadordeConfiguracion.getWriters();
                    }

                    @Override
                    public Optional<ServerHttpRequest> serverRequest() {
                        return Optional.of(exchange.getRequest());
                    }

                    @Override
                    public Map<String, Object> hints() {
                        return Map.of();
                    }
                }).timeout(Duration.ofSeconds(TIEMPO_AGOTADO_RESPUESTA))
                .doOnError(err -> log.error("[GlobalErrorWebExceptionHandler] Error escribiendo la respuesta", err))
                .onErrorResume(err -> {
                    if (!response.isCommitted()) {
                        response.setStatusCode(HttpStatus.INTERNAL_SERVER_ERROR);
                    }
                    return response.setComplete();
                });
    }
}
