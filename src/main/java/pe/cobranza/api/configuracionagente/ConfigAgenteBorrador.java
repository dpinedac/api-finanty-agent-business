package pe.cobranza.api.configuracionagente;

import jakarta.persistence.*;
import org.hibernate.annotations.MapKeyJdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Trabajo en curso de la consola para un ámbito: a lo sumo un borrador por ámbito (la clave es el ámbito).
 * Al publicar se elimina. Sus archivos viven en config_agente_borrador_archivo.
 */
@Entity
@Table(name = "TM_CONFIG_AGENTE_BORRADOR")
public class ConfigAgenteBorrador {
    @Id
    @Column(name = "vAmbito", length = 32)
    private String ambito;
    @Column(name = "vAutor", nullable = false, length = 100)
    private String autor;
    @Column(name = "vComentario", length = 500)
    private String comentario;
    /** Último guardado. */
    @Column(name = "dFecha", nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();
    /** nombreArchivo -> contenido (texto UTF-8). */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "TM_CONFIG_AGENTE_BORRADOR_ARCHIVO", joinColumns = @JoinColumn(name = "vAmbito"))
    @MapKeyColumn(name = "vNombre", length = 32, nullable = false)
    @MapKeyJdbcTypeCode(SqlTypes.NVARCHAR) // la clave es nvarchar(32); @Nationalized es solo para el contenido
    @Lob
    @Nationalized // nvarchar(max) en SQL Server, como en specs/sql/fntagent/01_crear_tablas_fntagent.sql
    @Column(name = "vContenido", nullable = false)
    private Map<String, String> archivos = new LinkedHashMap<>();

    protected ConfigAgenteBorrador() {}

    public ConfigAgenteBorrador(String ambito, String autor, String comentario, Map<String, String> archivos) {
        this.ambito = ambito;
        reemplazar(autor, comentario, archivos);
    }

    /** Reemplaza por completo autor, comentario y archivos, y actualiza la fecha de guardado. */
    public void reemplazar(String autor, String comentario, Map<String, String> archivos) {
        this.autor = autor;
        this.comentario = comentario;
        this.fecha = LocalDateTime.now();
        this.archivos.clear();
        this.archivos.putAll(archivos);
    }

    public String getAmbito() { return ambito; }
    public String getAutor() { return autor; }
    public String getComentario() { return comentario; }
    public LocalDateTime getFecha() { return fecha; }
    public Map<String, String> getArchivos() { return archivos; }
}
