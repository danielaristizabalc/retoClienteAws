package co.com.pragma.r2dbc.configuracion.basededatos;

import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.pool.ConnectionPoolConfiguration;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.dialect.PostgresDialect;
import org.springframework.data.r2dbc.repository.config.EnableR2dbcRepositories;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.reactive.TransactionalOperator;

import static io.r2dbc.postgresql.PostgresqlConnectionFactoryProvider.SCHEMA;
import static io.r2dbc.spi.ConnectionFactoryOptions.*;

@Configuration
@RequiredArgsConstructor
@EnableTransactionManagement
@EnableR2dbcRepositories(basePackages = {
        "co.com.pragma.r2dbc.modelos",
        "co.com.pragma.r2dbc.repositorios",
}, entityOperationsRef = "clientesR2dbcEntityOperations")
public class ConfiguracionConexion {

    public static final String PROTOCOLO_BD = "postgresql";
    public static final String CONTROLADOR_BD = "pool";

    private final PropiedadesConexion propiedades;

    @Bean(name = "dbclientesConnectionFactory")
    public ConnectionFactory connectionFactory() throws Exception {
        validarConfiguracionPool();

        ConnectionFactory fabricaConexionBase = ConnectionFactories.get(ConnectionFactoryOptions.builder()
                .option(DRIVER, CONTROLADOR_BD)
                .option(PROTOCOL, PROTOCOLO_BD)
                .option(HOST, propiedades.getServidor())
                .option(PORT, propiedades.getPuerto())
                .option(DATABASE, propiedades.getBaseDatos())
                .option(USER, propiedades.getUsuario())
                .option(PASSWORD, propiedades.getClave())
                .option(SSL, propiedades.isSsl())
                .option(SCHEMA, propiedades.getEsquema())
                .option(CONNECT_TIMEOUT, propiedades.getTiempoDeEsperaDeConexion())
                .option(STATEMENT_TIMEOUT, propiedades.getTiempoDeEsperaDeEjecucionSql())
                .option(LOCK_WAIT_TIMEOUT, propiedades.getTiempoDeEsperaDeBloqueo())
                .build());

        ConnectionPoolConfiguration configuracion = ConnectionPoolConfiguration.builder(fabricaConexionBase)
                .minIdle(propiedades.getConexionesMinimasInactivas())
                .maxIdleTime(propiedades.getTiempoMaximoDeInactividad())
                .initialSize(propiedades.getConexionesInicialesDelPool())
                .maxSize(propiedades.getConexionesMaximasDelPool())
                .maxCreateConnectionTime(propiedades.getTiempoMaximoDeCreacionDeConexion())
                .maxValidationTime(propiedades.getTiempoMaximoDeValidacion())
                .validationQuery(propiedades.getConsultaDeValidacion())
                .maxLifeTime(propiedades.getTiempoMaximoDeVida())
                .backgroundEvictionInterval(propiedades.getIntervaloLimpiezaConexionesInactivas())
                .build();
        return new ConnectionPool(configuracion);
    }


    private void validarConfiguracionPool() throws Exception {
        int conexionesIniciales = propiedades.getConexionesInicialesDelPool();
        int conexionesMaximas = propiedades.getConexionesMaximasDelPool();
        int conexionesMinimas = propiedades.getConexionesMinimasInactivas();

        if (conexionesMinimas > conexionesMaximas) {
            throw new Exception("Las conexiones m\u00EDnimas inactivas no pueden ser mayores que las conexiones m\u00E1ximas del pool");
        }

        if (conexionesIniciales > conexionesMaximas) {
            throw new Exception("Las conexiones iniciales no pueden ser mayores que las conexiones m\u00E1ximas del pool");
        }
    }


    @Bean(name = "clientesR2dbcEntityOperations")
    @Primary
    public R2dbcEntityOperations clientesR2dbcEntityOperations(@Qualifier("dbclientesConnectionFactory") ConnectionFactory fabricaConexion) {
        DatabaseClient clienteBaseDatos = DatabaseClient.create(fabricaConexion);
        return new R2dbcEntityTemplate(clienteBaseDatos, PostgresDialect.INSTANCE);
    }

    @Bean
    public ReactiveTransactionManager transactionManager(@Qualifier("dbclientesConnectionFactory") ConnectionFactory fabricaConexion) {
        return new R2dbcTransactionManager(fabricaConexion);
    }

    @Bean
    public TransactionalOperator transactionalOperator(ReactiveTransactionManager gestorTransacciones) {
        return TransactionalOperator.create(gestorTransacciones);
    }
}
