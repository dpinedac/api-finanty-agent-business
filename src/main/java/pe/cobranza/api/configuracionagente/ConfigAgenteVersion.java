package pe.cobranza.api.configuracionagente;

import jakarta.persistence.*;
import org.hibernate.annotations.MapKeyJdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Versión publicada e inmutable de la configuración de un ámbito (global o un perfil del agente).
 * Sus archivos (prompt.md, guion.json, config.yaml, global.yaml) viven en config_agente_version_archivo.
 * La versión vigente del ámbito es la de mayor número.
 */
@Entity
@Table(name = "TM_CONFIG_AGENTE_VERSION",
        uniqueConstraints = @UniqueConstraint(name = "UQ_TM_CONFIG_AGENTE_VERSION", columnNames = {"vAmbito", "iNumero"}))
public class ConfigAgenteVersion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @Column(name = "vAmbito", nullable = false, length = 32)
    private String ambito;
    @Column(name = "iNumero", nullable = false)
    private int numero;
    @Column(name = "vAutor", nullable = false, length = 100)
    private String autor;
    @Column(name = "vComentario", length = 500)
    private String comentario;
    @Column(name = "dFecha", nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();
    /** nombreArchivo -> contenido (texto UTF-8). */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "TM_CONFIG_AGENTE_VERSION_ARCHIVO", joinColumns = @JoinColumn(name = "iVersionId"))
    @MapKeyColumn(name = "vNombre", length = 32, nullable = false)
    @MapKeyJdbcTypeCode(SqlTypes.NVARCHAR) // la clave es nvarchar(32); @Nationalized es solo para el contenido
    @Lob
    @Nationalized // nvarchar(max) en SQL Server, como en specs/sql/fntagent/01_crear_tablas_fntagent.sql
    @Column(name = "vContenido", nullable = false)
    private Map<String, String> archivos = new LinkedHashMap<>();

    protected ConfigAgenteVersion() {}

    public ConfigAgenteVersion(String ambito, int numero, String autor, String comentario, Map<String, String> archivos) {
        this.ambito = ambito;
        this.numero = numero;
        this.autor = autor;
        this.comentario = comentario;
        this.archivos = new LinkedHashMap<>(archivos);
    }

    public Long getId() { return id; }
    public String getAmbito() { return ambito; }
    public int getNumero() { return numero; }
    public String getAutor() { return autor; }
    public String getComentario() { return comentario; }
    public LocalDateTime getFecha() { return fecha; }
    public Map<String, String> getArchivos() { return archivos; }
}
