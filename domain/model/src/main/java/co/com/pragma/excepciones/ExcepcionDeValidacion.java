package co.com.pragma.excepciones;

import co.com.pragma.excepciones.mensajes.ErroresValidacion;
import lombok.Getter;

@Getter
public class ExcepcionDeValidacion extends RuntimeException {
    private ErroresValidacion erroresValidacion;

    public ExcepcionDeValidacion(String mensaje) {
        this(ErroresValidacion.DATOS_INVALIDOS, mensaje);
    }

    public ExcepcionDeValidacion(ErroresValidacion erroresValidacion, String mensajePersonalizado) {
        super(mensajePersonalizado);
        this.erroresValidacion = erroresValidacion;
    }

    public String getCodigo() {
        return erroresValidacion.getCodigo();
    }
}
