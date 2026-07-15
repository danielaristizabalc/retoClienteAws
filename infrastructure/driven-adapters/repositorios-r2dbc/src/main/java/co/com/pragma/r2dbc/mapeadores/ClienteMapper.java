package co.com.pragma.r2dbc.mapeadores;

import co.com.pragma.model.Cliente;
import co.com.pragma.r2dbc.modelos.EntidadCliente;
import org.springframework.stereotype.Component;

@Component
public class ClienteMapper {

    public Cliente toDominio(EntidadCliente entidadCliente) {
        if (entidadCliente == null) {
            return null;
        }
        return new Cliente(
                entidadCliente.id(),
                entidadCliente.numeroIdentificacion(),
                entidadCliente.nombre(),
                entidadCliente.email());
    }

    public EntidadCliente toEntidad(Cliente cliente){
        if (cliente == null) {
            return null;
        }
        return new EntidadCliente(
                cliente.id(),
                cliente.numeroIdentificacion(),
                cliente.nombre(),
                cliente.email());
    }
}
