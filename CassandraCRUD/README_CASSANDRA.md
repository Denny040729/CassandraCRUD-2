# Adaptacion a Cassandra

Este proyecto usa Cassandra mediante `com.datastax.oss:java-driver-core`.

## Docker

Arrancar Cassandra:

```powershell
docker compose -f docker-compose.cassandra.yml up -d
```

Si existe un contenedor antiguo usando el puerto `9042`, detenlo antes de levantar este compose.

El contenedor nuevo se llama `CassandraCrud`.

La configuracion de la aplicacion esta en:

```text
src/main/resources/cassandra.properties
```

Valores por defecto:

```properties
host=127.0.0.1
port=9042
datacenter=datacenter1
keyspace=cassandracrud_kv
requestTimeoutSeconds=30
```

## Modelo clave-valor

La aplicacion crea automaticamente el keyspace y estas tablas al iniciar:

```sql
CREATE TABLE personas (
  id text PRIMARY KEY,
  nombres text,
  apellidos text,
  fecha_nac date,
  experiencia int
);

CREATE TABLE recetas (
  id text PRIMARY KEY,
  nombre_plato text,
  tiempo_preparacion int,
  porciones int,
  dificultad text,
  tipo_comida text,
  region text,
  ingredientes list<text>,
  instrucciones list<text>
);

CREATE TABLE relaciones_by_persona (
  persona_origen_id text,
  persona_destino_id text,
  tipo_relacion text,
  fecha timestamp,
  PRIMARY KEY ((persona_origen_id), persona_destino_id, tipo_relacion)
);
```

En Cassandra no hay grafos nativos; por eso las relaciones se guardan como filas consultables por `persona_origen_id`.
