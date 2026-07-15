package co.com.pragma.excepciones.mensajes;


import lombok.Getter;

@Getter
public enum ErroresValidacion {
    DATOS_INVALIDOS("GST-VAL-001", "Error en los datos enviados en la petici\u00f3n"),
    CAMPO_DUPLICADO("GST-VAL-002", "Error por campo duplicado"),
    ERROR_BASE_DE_DATOS("GST-VAL-003", "Error base de datos");

    private final String codigo;
    private final String mensaje;

    ErroresValidacion(String codigo, String mensaje) {
        this.codigo = codigo;
        this.mensaje = mensaje;
    }
}
