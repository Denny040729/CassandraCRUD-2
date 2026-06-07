# Cassandra CRUD

Aplicacion web Java/Jakarta con dos CRUDs principales:

- CRUD de personas.
- CRUD de recetas de cocina.

El proyecto fue adaptado para usar Cassandra como gestor de base de datos. Cassandra trabaja mejor con consultas por clave, por eso el modelo usa tablas donde el identificador `id` funciona como clave primaria.

## Flujo general

La aplicacion sigue esta estructura:

```text
JSP -> Servlet Controller -> Clase DB -> Cassandra
```

Es decir:

```text
Vista web -> Controlador -> Persistencia -> Base de datos
```

Los JSP muestran formularios y tablas. Los controladores reciben las acciones del usuario. Las clases de persistencia hacen las operaciones contra Cassandra.

## Conexion a Cassandra

La clase principal de conexion es:

```text
src/main/java/com/mycompany/cassandracrud/bean/CassandraBean.java
```

Esta clase:

- Lee la configuracion desde `src/main/resources/cassandra.properties`.
- Abre la sesion con Cassandra.
- Crea el keyspace si no existe.
- Crea automaticamente las tablas necesarias.
- Usa una instancia compartida para evitar abrir varias conexiones innecesarias.

Configuracion por defecto:

```properties
host=127.0.0.1
port=9042
datacenter=datacenter1
keyspace=cassandracrud_kv
requestTimeoutSeconds=30
```

## Docker

Para iniciar Cassandra:

```powershell
docker compose -f docker-compose.cassandra.yml up -d
```

El contenedor nuevo se llama:

```text
CassandraCrud
```

Si existe un contenedor anterior usando el puerto `9042`, detenlo antes:

```powershell
docker stop neo4jcrud-cassandra
docker rm neo4jcrud-cassandra
```

## Ver datos guardados

Entrar al contenedor:

```powershell
docker exec -it CassandraCrud cqlsh
```

Dentro de `cqlsh`:

```sql
DESCRIBE KEYSPACES;

USE cassandracrud_kv;

DESCRIBE TABLES;

SELECT * FROM personas;

SELECT * FROM recetas;

SELECT * FROM relaciones_by_persona;
```

Para salir:

```sql
exit;
```

## Modelo clave-valor

La aplicacion crea estas tablas:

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

En Cassandra no hay grafos nativos. Por eso las relaciones entre personas se guardan como filas consultables por `persona_origen_id`.

## CRUD de personas

El CRUD de personas permite:

- Crear personas.
- Listar personas.
- Editar personas.
- Eliminar personas.
- Crear relaciones entre personas.

### Clases principales

```text
src/main/java/com/mycompany/cassandracrud/controlador/PersonasController.java
```

`PersonasController` recibe las peticiones web de `/personas` y decide que accion ejecutar segun el parametro `accion`.

Acciones principales:

```text
listar
agregar
guardar
editar
eliminar
```

Esta clase no guarda datos directamente. Coordina la peticion, llama a la clase de persistencia y envia el resultado al JSP correspondiente.

```text
src/main/java/com/mycompany/cassandracrud/persistencia/PersonaDB.java
```

`PersonaDB` contiene la logica de acceso a Cassandra para personas.

Metodos principales:

```java
insertar()
editar()
eliminar()
buscar()
getPersonas()
```

Cada persona se guarda en la tabla `personas` usando un `id` unico como clave primaria.

### Relaciones entre personas

Las relaciones se guardan en:

```text
relaciones_by_persona
```

La relacion se representa asi:

```text
persona_origen_id -> persona_destino_id -> tipo_relacion
```

Ejemplo:

```text
Persona A -> Persona B -> AMIGO_DE
```

Como Cassandra no es una base de grafos, esta tabla permite consultar rapidamente las relaciones de una persona origen.

## CRUD de recetas

El CRUD de recetas permite:

- Crear recetas.
- Listar recetas.
- Editar recetas.
- Eliminar recetas.
- Guardar ingredientes.
- Guardar instrucciones.
- Guardar tipo de comida y region.

## Clases importantes del CRUD de recetas

### RecetasController

```text
src/main/java/com/mycompany/cassandracrud/controlador/RecetasController.java
```

Es el servlet principal del CRUD de recetas. Recibe las acciones desde la pagina web:

```text
listar
agregar
guardar
editar
eliminar
```

Su trabajo es:

- Leer los datos del formulario.
- Construir un objeto `RecetaRequest`.
- Validar los campos principales.
- Llamar a `RecetaDB`.
- Redirigir o mostrar la lista de recetas.

### RecetaDB

```text
src/main/java/com/mycompany/cassandracrud/persistencia/RecetaDB.java
```

Es la clase mas importante para explicar la logica del CRUD de recetas. Se encarga de guardar, consultar, editar y eliminar recetas en Cassandra.

Metodos principales:

```java
getRecetas()
buscar()
insertar()
editar()
eliminar()
validar()
```

La tabla principal es:

```text
recetas
```

Cada receta se guarda por `id`. Dentro de la misma fila se guardan los datos generales, ingredientes e instrucciones.

### Receta

```text
src/main/java/com/mycompany/cassandracrud/modelo/Receta.java
```

Representa una receta ya guardada o recuperada de Cassandra.

Campos principales:

```text
id
nombre_plato
tiempo_preparacion
porciones
dificultad
tipoComida
region
ingredientes
instrucciones
```

### RecetaRequest

```text
src/main/java/com/mycompany/cassandracrud/modelo/RecetaRequest.java
```

Representa los datos que vienen desde el formulario web.

Es util porque los formularios envian los datos como texto. Por ejemplo, `tiempo_preparacion` y `porciones` llegan como `String`, y despues `RecetaDB` los convierte a numeros antes de guardarlos en Cassandra.

### Ingrediente

```text
src/main/java/com/mycompany/cassandracrud/modelo/Ingrediente.java
```

Representa cada ingrediente de una receta.

Campos:

```text
nombre
cantidad
unidad
```

## Logica del CRUD de recetas

El flujo del CRUD de recetas es:

```text
formularioreceta.jsp -> RecetasController -> RecetaDB -> Cassandra
```

Cuando el usuario crea o edita una receta:

1. El usuario llena el formulario en la vista JSP.
2. El formulario envia los datos al servlet `RecetasController`.
3. `RecetasController` lee los parametros del formulario.
4. Se construye un objeto `RecetaRequest`.
5. Se validan campos como nombre, tiempo, porciones y dificultad.
6. Si es una receta nueva, `RecetaDB` genera un `id`.
7. Si es una receta existente, `RecetaDB` actualiza la fila segun el `id`.
8. Cassandra guarda la receta en la tabla `recetas`.
9. El controlador vuelve a mostrar el listado de recetas.

En Cassandra, los ingredientes e instrucciones se guardan como listas dentro del mismo registro. Por eso funciona como un modelo clave-valor:

```text
clave: id de la receta
valor: datos generales + ingredientes + instrucciones
```

## Guion corto para explicar recetas en video

Puedes decir:

```text
El CRUD de recetas inicia en la vista JSP, donde el usuario llena el formulario.
Cuando se guarda, la peticion llega a RecetasController, que lee los datos del formulario y construye un objeto RecetaRequest.
Despues valida los campos obligatorios y llama a RecetaDB.
La clase RecetaDB es la encargada de comunicarse con Cassandra.
Si es una receta nueva, genera un id y la inserta; si ya existe, actualiza el registro.
Cassandra guarda cada receta usando su id como clave primaria, y dentro del mismo registro guarda los datos generales, ingredientes e instrucciones.
Finalmente el controlador vuelve a listar las recetas en la pagina web.
```

## Resumen para exposicion

La logica se divide en tres partes:

```text
1. Los JSP muestran formularios y tablas.
2. Los controladores reciben acciones del usuario.
3. Las clases DB hacen las operaciones en Cassandra.
```

Para explicar el CRUD de recetas, las clases mas importantes son:

```text
RecetasController
RecetaDB
Receta
RecetaRequest
Ingrediente
CassandraBean
```
