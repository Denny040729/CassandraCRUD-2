package com.mycompany.cassandracrud.utiles;

import com.datastax.oss.driver.api.core.CqlSession;
import com.mycompany.cassandracrud.bean.CassandraBean;

public class ConexionCassandra {

    private CassandraBean cassandraBean;

    public boolean crearConexion() {
        if (cassandraBean == null) {
            cassandraBean = CassandraBean.getInstance();
        }
        return cassandraBean.checkConnection();
    }

    public CqlSession getSession() throws Exception {
        if (cassandraBean == null && !crearConexion()) {
            throw new Exception("No se ha podido crear la conexion con Cassandra");
        }
        return cassandraBean.getSession();
    }

    public void cerrarConexion() {
        if (cassandraBean != null) {
            cassandraBean.close();
            cassandraBean = null;
        }
    }
}

