package co.com.pragma.r2dbc.configuracion.basededatos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Data
@NoArgsConstructor
@AllArgsConstructor
@ConfigurationProperties(prefix = "basedatos.clientes")
@Component
public class PropiedadesConexion {
    private String servidor;
    private Integer puerto;
    private String baseDatos;
    private String esquema;
    private String usuario;
    @ToString.Exclude
    private String clave;
    private boolean ssl;
    private int conexionesInicialesDelPool;
    private int conexionesMaximasDelPool;
    private int conexionesMinimasInactivas;
    private Duration tiempoMaximoDeInactividad;
    private Duration tiempoMaximoDeVida;
    private Duration tiempoMaximoDeCreacionDeConexion;
    private Duration tiempoMaximoDeValidacion;
    private Duration tiempoDeEsperaDeConexion;
    private Duration tiempoDeEsperaDeEjecucionSql;
    private Duration tiempoDeEsperaDeBloqueo;
    private String consultaDeValidacion;
    private Duration intervaloLimpiezaConexionesInactivas;
}