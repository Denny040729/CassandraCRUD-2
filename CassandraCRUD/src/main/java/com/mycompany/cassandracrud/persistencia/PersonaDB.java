package com.mycompany.cassandracrud.persistencia;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.Row;
import com.mycompany.cassandracrud.modelo.Persona;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PersonaDB {
    private static final Logger logger = LoggerFactory.getLogger(PersonaDB.class);
    private final CqlSession session;

    public PersonaDB(CqlSession session) {
        this.session = session;
    }

    public String validar(String nombres, String apellidos, String fechaNacStr, String experienciaStr) {
        if (nombres == null || nombres.trim().isEmpty()) {
            return "El nombre es obligatorio";
        }
        if (apellidos == null || apellidos.trim().isEmpty()) {
            return "El apellido es obligatorio";
        }
        if (fechaNacStr == null || fechaNacStr.trim().isEmpty()) {
            return "La fecha de nacimiento es obligatoria";
        }
        try {
            LocalDate.parse(fechaNacStr);
        } catch (Exception e) {
            return "Formato de fecha invalido (use yyyy-MM-dd)";
        }
        try {
            int exp = Integer.parseInt(experienciaStr);
            if (exp < 0 || exp > 50) {
                return "Experiencia debe estar entre 0 y 50 anios";
            }
        } catch (NumberFormatException e) {
            return "Experiencia debe ser un numero entero";
        }
        return "";
    }

    public boolean insertar(String nombres, String apellidos, String fechaNacStr, String experienciaStr) {
        try {
            String id = UUID.randomUUID().toString();
            session.execute("""
                    INSERT INTO personas (id, nombres, apellidos, fecha_nac, experiencia)
                    VALUES (?, ?, ?, ?, ?)
                    """, id, nombres, apellidos, LocalDate.parse(fechaNacStr), Integer.parseInt(experienciaStr));
            return true;
        } catch (Exception e) {
            logger.error("Error insertando persona", e);
            return false;
        }
    }

    public boolean editar(String codigo, String nombres, String apellidos, String fechaNacStr, String experienciaStr) {
        try {
            session.execute("""
                    UPDATE personas
                    SET nombres = ?, apellidos = ?, fecha_nac = ?, experiencia = ?
                    WHERE id = ?
                    """, nombres, apellidos, LocalDate.parse(fechaNacStr), Integer.parseInt(experienciaStr), codigo);
            return true;
        } catch (Exception e) {
            logger.error("Error editando persona", e);
            return false;
        }
    }

    public boolean eliminar(String codigo) {
        try {
            session.execute("DELETE FROM personas WHERE id = ?", codigo);
            session.execute("DELETE FROM relaciones_by_persona WHERE persona_origen_id = ?", codigo);
            for (Row row : session.execute("SELECT persona_origen_id, tipo_relacion FROM relaciones_by_persona")) {
                session.execute("""
                        DELETE FROM relaciones_by_persona
                        WHERE persona_origen_id = ? AND persona_destino_id = ? AND tipo_relacion = ?
                        """, row.getString("persona_origen_id"), codigo, row.getString("tipo_relacion"));
            }
            return true;
        } catch (Exception e) {
            logger.error("Error eliminando persona", e);
            return false;
        }
    }

    public Persona buscar(String codigo) {
        Row row = session.execute("""
                SELECT id, nombres, apellidos, fecha_nac, experiencia
                FROM personas
                WHERE id = ?
                """, codigo).one();
        return row == null ? null : mapearPersona(row);
    }

    public List<Persona> getPersonas() {
        List<Persona> personas = new ArrayList<>();
        for (Row row : session.execute("SELECT id, nombres, apellidos, fecha_nac, experiencia FROM personas")) {
            personas.add(mapearPersona(row));
        }
        personas.sort(Comparator.comparing(Persona::getApellidos, Comparator.nullsLast(String::compareToIgnoreCase)));
        return personas;
    }

    public boolean crearRelacion(String personaOrigenId, String personaDestinoId, String tipoRelacion) {
        try {
            session.execute("""
                    INSERT INTO relaciones_by_persona
                    (persona_origen_id, persona_destino_id, tipo_relacion, fecha)
                    VALUES (?, ?, ?, ?)
                    """, personaOrigenId, personaDestinoId, tipoRelacion, Instant.now());
            return true;
        } catch (Exception e) {
            logger.error("Error creando relacion", e);
            return false;
        }
    }

    public boolean existeRelacion(String personaOrigenId, String personaDestinoId, String tipoRelacion) {
        Row row = session.execute("""
                SELECT persona_destino_id
                FROM relaciones_by_persona
                WHERE persona_origen_id = ? AND persona_destino_id = ? AND tipo_relacion = ?
                """, personaOrigenId, personaDestinoId, tipoRelacion).one();
        return row != null;
    }

    public List<Map<String, Object>> getRelacionesDePersona(String personaId) {
        List<Map<String, Object>> relaciones = new ArrayList<>();
        for (Row relacion : session.execute("""
                SELECT persona_destino_id, tipo_relacion, fecha
                FROM relaciones_by_persona
                WHERE persona_origen_id = ?
                """, personaId)) {
            Persona destino = buscar(relacion.getString("persona_destino_id"));
            if (destino == null) {
                continue;
            }
            relaciones.add(Map.of(
                    "id", destino.getId(),
                    "nombres", destino.getNombres(),
                    "apellidos", destino.getApellidos(),
                    "tipoRelacion", relacion.getString("tipo_relacion"),
                    "fechaRelacion", Date.from(relacion.getInstant("fecha"))
            ));
        }
        return relaciones;
    }

    public boolean eliminarRelacion(String personaOrigenId, String personaDestinoId, String tipoRelacion) {
        try {
            session.execute("""
                    DELETE FROM relaciones_by_persona
                    WHERE persona_origen_id = ? AND persona_destino_id = ? AND tipo_relacion = ?
                    """, personaOrigenId, personaDestinoId, tipoRelacion);
            return true;
        } catch (Exception e) {
            logger.error("Error eliminando relacion", e);
            return false;
        }
    }

    public List<Persona> getTodasPersonas() {
        return getPersonas();
    }

    private Persona mapearPersona(Row row) {
        return new Persona(
                row.getString("id"),
                row.getString("nombres"),
                row.getString("apellidos"),
                row.getLocalDate("fecha_nac"),
                row.getInt("experiencia")
        );
    }
}

