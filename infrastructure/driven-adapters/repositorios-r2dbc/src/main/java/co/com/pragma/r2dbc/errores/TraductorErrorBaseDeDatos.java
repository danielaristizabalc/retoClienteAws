package co.com.pragma.r2dbc.errores;

import co.com.pragma.excepciones.ExcepcionDeValidacion;
import co.com.pragma.excepciones.mensajes.ErroresValidacion;

public class TraductorErrorBaseDeDatos {

    public static ExcepcionDeValidacion traducir(Throwable error) {
        String msg = error.getMessage();
        return validarErrorBaseDeDatos(msg)
                ? new ExcepcionDeValidacion(ErroresValidacion.CAMPO_DUPLICADO, ErroresValidacion.CAMPO_DUPLICADO.getMensaje())
                : new ExcepcionDeValidacion(ErroresValidacion.ERROR_BASE_DE_DATOS, ErroresValidacion.ERROR_BASE_DE_DATOS.getMensaje());
    }

    private static boolean validarErrorBaseDeDatos(String msg) {
        return esViolacionDuplicado(msg) ||
                esViolacionNotNull(msg) ||
                esValorMuyLargo(msg) ||
                esErrorTipoDato(msg) ||
                esViolacionForeignKey(msg) ||
                esViolacionCheckConstraint(msg) ||
                esDeadlock(msg) ||
                esErrorConexion(msg);
    }

    public static boolean esViolacionDuplicado(String mensajeError) {
        return mensajeError != null && mensajeError.contains("duplicate key");
    }

    public static boolean esViolacionNotNull(String mensajeError) {
        return mensajeError != null && mensajeError.contains("not-null constraint");
    }

    public static boolean esViolacionForeignKey(String mensajeError) {
        return mensajeError != null && mensajeError.contains("violates foreign key constraint");
    }

    public static boolean esViolacionCheckConstraint(String mensajeError) {
        return mensajeError != null && mensajeError.contains("violates check constraint");
    }

    public static boolean esValorMuyLargo(String mensajeError) {
        return mensajeError != null && mensajeError.contains("value too long for type");
    }

    public static boolean esErrorTipoDato(String mensajeError) {
        return mensajeError != null && mensajeError.contains("invalid input syntax for type");
    }

    public static boolean esErrorConexion(String mensajeError) {
        return mensajeError != null &&
                (mensajeError.contains("Connection refused") ||
                        mensajeError.contains("could not connect") ||
                        mensajeError.contains("Timeout"));
    }

    public static boolean esDeadlock(String mensajeError) {
        return mensajeError != null && mensajeError.contains("deadlock detected");
    }
}
