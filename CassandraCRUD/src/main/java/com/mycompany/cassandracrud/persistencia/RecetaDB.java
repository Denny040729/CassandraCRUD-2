package com.mycompany.cassandracrud.persistencia;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.Row;
import com.mycompany.cassandracrud.modelo.Ingrediente;
import com.mycompany.cassandracrud.modelo.Receta;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RecetaDB {
    private static final Logger logger = LoggerFactory.getLogger(RecetaDB.class);
    private final CqlSession session;

    public RecetaDB(CqlSession session) {
        this.session = session;
    }

    public List<Receta> getRecetas() {
        List<Receta> recetas = new ArrayList<>();
        try {
            for (Row row : session.execute("""
                    SELECT id, nombre_plato, tiempo_preparacion, porciones, dificultad,
                           tipo_comida, region, ingredientes, instrucciones
                    FROM recetas
                    """)) {
                recetas.add(mapearReceta(row));
            }
            recetas.sort(Comparator.comparing(Receta::getNombre_plato, Comparator.nullsLast(String::compareToIgnoreCase)));
        } catch (Exception e) {
            logger.error("Error listando recetas", e);
        }
        return recetas;
    }

    public Receta buscar(String codigo) {
        try {
            Row row = session.execute("""
                    SELECT id, nombre_plato, tiempo_preparacion, porciones, dificultad,
                           tipo_comida, region, ingredientes, instrucciones
                    FROM recetas
                    WHERE id = ?
                    """, codigo).one();
            return row == null ? null : mapearReceta(row);
        } catch (Exception e) {
            logger.error("Error buscando receta", e);
            return null;
        }
    }

    public boolean insertar(String nombrePlato, String tiempo, String porciones, String dificultad,
                            String tipoComida, String region, List<Ingrediente> ingredientes, List<String> instrucciones) {
        return guardar(UUID.randomUUID().toString(), nombrePlato, tiempo, porciones, dificultad,
                tipoComida, region, ingredientes, instrucciones);
    }

    public boolean editar(String codigo, String nombrePlato, String tiempo, String porciones, String dificultad,
                          String tipoComida, String region, List<Ingrediente> ingredientes, List<String> instrucciones) {
        return guardar(codigo, nombrePlato, tiempo, porciones, dificultad, tipoComida, region, ingredientes, instrucciones);
    }

    public boolean eliminar(String codigo) {
        try {
            session.execute("DELETE FROM recetas WHERE id = ?", codigo);
            return true;
        } catch (Exception e) {
            logger.error("Error eliminando receta", e);
            return false;
        }
    }

    public String validar(String nombrePlato, String tiempo, String porciones, String dificultad) {
        StringBuilder resultado = new StringBuilder();

        if (nombrePlato == null || nombrePlato.isBlank()) {
            resultado.append("<p>El nombre del plato no puede estar vacio.</p>");
        }
        if (tiempo == null || tiempo.isBlank() || !tiempo.matches("^[0-9]+$")) {
            resultado.append("<p>El tiempo debe ser un numero.</p>");
        }
        if (porciones == null || porciones.isBlank() || !porciones.matches("^[0-9]+$")) {
            resultado.append("<p>Las porciones deben ser un numero.</p>");
        }
        if (dificultad == null || dificultad.isBlank()) {
            resultado.append("<p>La dificultad no puede estar vacia.</p>");
        }

        return resultado.toString();
    }

    private boolean guardar(String id, String nombrePlato, String tiempo, String porciones, String dificultad,
                            String tipoComida, String region, List<Ingrediente> ingredientes, List<String> instrucciones) {
        try {
            session.execute("""
                    INSERT INTO recetas
                    (id, nombre_plato, tiempo_preparacion, porciones, dificultad,
                     tipo_comida, region, ingredientes, instrucciones)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id,
                    nombrePlato,
                    Integer.parseInt(tiempo),
                    Integer.parseInt(porciones),
                    dificultad,
                    normalizar(tipoComida),
                    normalizar(region),
                    codificarIngredientes(ingredientes),
                    limpiarLista(instrucciones));
            return true;
        } catch (Exception e) {
            logger.error("Error guardando receta", e);
            return false;
        }
    }

    private Receta mapearReceta(Row row) {
        Receta receta = new Receta();
        receta.setId(row.getString("id"));
        receta.setNombre_plato(row.getString("nombre_plato"));
        receta.setTiempo_preparacion(row.getInt("tiempo_preparacion"));
        receta.setPorciones(row.getInt("porciones"));
        receta.setDificultad(row.getString("dificultad"));
        receta.setTipoComida(row.getString("tipo_comida"));
        receta.setRegion(row.getString("region"));
        receta.setIngredientes(decodificarIngredientes(row.getList("ingredientes", String.class)));
        receta.setInstrucciones(limpiarLista(row.getList("instrucciones", String.class)));
        return receta;
    }

    private List<String> codificarIngredientes(List<Ingrediente> ingredientes) {
        List<String> resultado = new ArrayList<>();
        if (ingredientes == null) {
            return resultado;
        }
        for (Ingrediente ingrediente : ingredientes) {
            if (ingrediente.getNombre() == null || ingrediente.getNombre().isBlank()) {
                continue;
            }
            resultado.add(escapar(ingrediente.getNombre().trim()) + "|"
                    + ingrediente.getCantidad() + "|"
                    + escapar(normalizar(ingrediente.getUnidad())));
        }
        return resultado;
    }

    private List<Ingrediente> decodificarIngredientes(List<String> valores) {
        List<Ingrediente> ingredientes = new ArrayList<>();
        if (valores == null) {
            return ingredientes;
        }
        for (String valor : valores) {
            String[] partes = valor.split("\\|", -1);
            if (partes.length < 3) {
                continue;
            }
            ingredientes.add(new Ingrediente(
                    desescapar(partes[0]),
                    parseEntero(partes[1]),
                    desescapar(partes[2])
            ));
        }
        return ingredientes;
    }

    private List<String> limpiarLista(List<String> valores) {
        List<String> resultado = new ArrayList<>();
        if (valores == null) {
            return resultado;
        }
        for (String valor : valores) {
            if (valor != null && !valor.isBlank()) {
                resultado.add(valor.trim());
            }
        }
        return resultado;
    }

    private int parseEntero(String valor) {
        try {
            return Integer.parseInt(valor);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String normalizar(String valor) {
        return valor == null ? "" : valor.trim();
    }

    private String escapar(String valor) {
        return normalizar(valor).replace("\\", "\\\\").replace("|", "\\p");
    }

    private String desescapar(String valor) {
        return normalizar(valor).replace("\\p", "|").replace("\\\\", "\\");
    }
}

