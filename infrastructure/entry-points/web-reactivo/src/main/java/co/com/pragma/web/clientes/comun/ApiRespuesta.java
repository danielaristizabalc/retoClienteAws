package co.com.pragma.web.clientes.comun;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Builder
@Getter
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@NoArgsConstructor
@AllArgsConstructor
public class ApiRespuesta<T> {
    private String titulo;
    private String detalle;
    private String codigo;
    private ZonedDateTime fecha;
    private String cantidadRegistros;
    private T datos;
}
