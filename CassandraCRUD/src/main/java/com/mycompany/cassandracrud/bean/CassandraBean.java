package com.mycompany.cassandracrud.bean;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.config.DefaultDriverOption;
import com.datastax.oss.driver.api.core.config.DriverConfigLoader;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CassandraBean {

    private static final Logger logger = LoggerFactory.getLogger(CassandraBean.class);
    private static CassandraBean instancia;

    private CqlSession session;
    private String host;
    private int port;
    private String datacenter;
    private String keyspace;
    private int requestTimeoutSeconds;

    private CassandraBean() {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("cassandra.properties")) {
            Properties props = new Properties();
            if (input != null) {
                props.load(input);
            } else {
                logger.warn("No se encontro cassandra.properties; se usaran valores locales por defecto");
            }

            this.host = props.getProperty("host", "127.0.0.1");
            this.port = Integer.parseInt(props.getProperty("port", "9042"));
            this.datacenter = props.getProperty("datacenter", "datacenter1");
            this.keyspace = props.getProperty("keyspace", "cassandracrud_kv");
            this.requestTimeoutSeconds = Integer.parseInt(props.getProperty("requestTimeoutSeconds", "30"));

            crearKeyspace();
            this.session = CqlSession.builder()
                    .addContactPoint(new InetSocketAddress(host, port))
                    .withLocalDatacenter(datacenter)
                    .withKeyspace(keyspace)
                    .withConfigLoader(configLoader())
                    .build();
            crearTablas();
            logger.info("Sesion Cassandra inicializada en {}:{} / keyspace {}", host, port, keyspace);
        } catch (Exception e) {
            logger.error("Error inicializando Cassandra", e);
            throw new RuntimeException(e);
        }
    }

    public static synchronized CassandraBean getInstance() {
        if (instancia == null || instancia.session == null || instancia.session.isClosed()) {
            instancia = new CassandraBean();
        }
        return instancia;
    }

    public CqlSession getSession() {
        if (session == null || session.isClosed()) {
            throw new IllegalStateException("Sesion Cassandra no inicializada");
        }
        return session;
    }

    public boolean checkConnection() {
        try {
            getSession().execute("SELECT release_version FROM system.local");
            return true;
        } catch (Exception e) {
            logger.error("Fallo la verificacion de conexion a Cassandra", e);
            return false;
        }
    }

    public void close() {
        if (session != null) {
            session.close();
            instancia = null;
            logger.info("Sesion Cassandra cerrada correctamente");
        }
    }

    private void crearKeyspace() {
        try (CqlSession bootstrap = CqlSession.builder()
                .addContactPoint(new InetSocketAddress(host, port))
                .withLocalDatacenter(datacenter)
                .withConfigLoader(configLoader())
                .build()) {
            bootstrap.execute("""
                    CREATE KEYSPACE IF NOT EXISTS %s
                    WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}
                    """.formatted(keyspace));
        }
    }

    private DriverConfigLoader configLoader() {
        Duration timeout = Duration.ofSeconds(requestTimeoutSeconds);
        return DriverConfigLoader.programmaticBuilder()
                .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, timeout)
                .withDuration(DefaultDriverOption.CONNECTION_INIT_QUERY_TIMEOUT, timeout)
                .withDuration(DefaultDriverOption.METADATA_SCHEMA_REQUEST_TIMEOUT, timeout)
                .build();
    }

    private void crearTablas() {
        session.execute("""
                CREATE TABLE IF NOT EXISTS personas (
                    id text PRIMARY KEY,
                    nombres text,
                    apellidos text,
                    fecha_nac date,
                    experiencia int
                )
                """);
        session.execute("""
                CREATE TABLE IF NOT EXISTS relaciones_by_persona (
                    persona_origen_id text,
                    persona_destino_id text,
                    tipo_relacion text,
                    fecha timestamp,
                    PRIMARY KEY ((persona_origen_id), persona_destino_id, tipo_relacion)
                )
                """);
        session.execute("""
                CREATE TABLE IF NOT EXISTS recetas (
                    id text PRIMARY KEY,
                    nombre_plato text,
                    tiempo_preparacion int,
                    porciones int,
                    dificultad text,
                    tipo_comida text,
                    region text,
                    ingredientes list<text>,
                    instrucciones list<text>
                )
                """);
    }
}

