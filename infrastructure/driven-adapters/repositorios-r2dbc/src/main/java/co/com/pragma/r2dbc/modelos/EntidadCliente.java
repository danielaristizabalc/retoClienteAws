package co.com.pragma.r2dbc.modelos;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("cliente")
public record EntidadCliente(
        @Id Long id,
        @Column("numero_identificacion") String numeroIdentificacion,
        @Column("nombre") String nombre,
        @Column("email") String email
) {
}