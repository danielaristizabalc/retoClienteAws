package co.com.pragma.web.clientes.comun.validadores;

import co.com.pragma.excepciones.ExcepcionDeValidacion;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Set;
import java.util.stream.Collectors;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ValidadorCampos {

    public static final String MENSAJE_ERRORES_VALIDACION = "Errores de validaci\u00F3n: ";
    private static final ValidatorFactory fabrica = Validation.buildDefaultValidatorFactory();
    private static final Validator validador = fabrica.getValidator();
    private static final String DELIMITADOR_ERRORES = "; ";

    public static <T> void ejecutar(T objeto) {
        Set<ConstraintViolation<T>> errores = validador.validate(objeto);

        if (!errores.isEmpty()) {
            String mensajes = errores.stream()
                    .map(ConstraintViolation::getMessage)
                    .collect(Collectors.joining(DELIMITADOR_ERRORES));
            throw new ExcepcionDeValidacion(MENSAJE_ERRORES_VALIDACION + mensajes);
        }
    }
}
