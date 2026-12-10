package pe.cobranza.api.llamada;

import jakarta.persistence.*;
import org.hibernate.annotations.Nationalized;
import java.time.LocalDateTime;

@Entity
@Table(name = "TT_RESULTADO_LLAMADA")
public class ResultadoLlamada {
    /**
     * Catálogo de tipificaciones del agente. Las ocho primeras son de la fase 1;
     * CONTACTO_VALIDADO, NO_EXISTE, INFORMADO y PROMESA_SIMPLE se agregaron para el validador y el seguimiento.
     * SIN_RESPUESTA: contesto pero nadie respondio en toda la llamada; lo registra el runtime del agente al
     * cerrar por silencio, nunca el LLM (aditivo, contrato 0.3.0).
     * El mapeo a las tipificaciones del discador vive en back-discador.
     */
    public enum Tipificacion {
        PROMESA_PAGO, RELLAMADA, RECHAZO, TERCERO, NUMERO_EQUIVOCADO, TRANSFERIDO, SIN_VALIDAR, OTRO,
        CONTACTO_VALIDADO, NO_EXISTE, INFORMADO, PROMESA_SIMPLE, SIN_RESPUESTA
    }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @Column(name = "vCallId")
    private String callId;
    @Column(name = "vDocumento")
    private String documento;
    @Enumerated(EnumType.STRING)
    @Column(name = "vTipificacion")
    private Tipificacion tipificacion;
    @Column(name = "vResumen", length = 2000)
    private String resumen;
    /** Hash del guion de campaña que interpretó el agente (aditivo). */
    @Column(name = "vGuionHash", length = 64)
    private String guionHash;
    /** Transcripción completa de la conversación (aditivo). */
    @Lob
    @Nationalized // nvarchar(max) en specs/sql/fntagent/01_crear_tablas_fntagent.sql
    @Column(name = "vTranscripcion")
    private String transcripcion;
    /** Resumen estructurado en JSON, definido por cada perfil del agente (aditivo). */
    @Lob
    @Nationalized // nvarchar(max) en specs/sql/fntagent/01_crear_tablas_fntagent.sql
    @Column(name = "vResumenEstructurado")
    private String resumenEstructurado;
    @Column(name = "dCreadoEn")
    private LocalDateTime creadoEn = LocalDateTime.now();
    /** Parte de una llamada de prueba (cabecera X-Llamada-Prueba): se excluye de reportes y lecturas. */
    @Column(name = "bEsPrueba", nullable = false)
    private boolean esPrueba = false;

    protected ResultadoLlamada() {}

    public ResultadoLlamada(String callId, String documento, Tipificacion tipificacion, String resumen) {
        this.callId = callId;
        this.documento = documento;
        this.tipificacion = tipificacion;
        this.resumen = resumen;
    }

    public ResultadoLlamada(String callId, String documento, Tipificacion tipificacion, String resumen,
                            String guionHash, String transcripcion, String resumenEstructurado) {
        this(callId, documento, tipificacion, resumen);
        this.guionHash = guionHash;
        this.transcripcion = transcripcion;
        this.resumenEstructurado = resumenEstructurado;
    }

    public Long getId() { return id; }
    public String getCallId() { return callId; }
    public String getDocumento() { return documento; }
    public Tipificacion getTipificacion() { return tipificacion; }
    public String getResumen() { return resumen; }
    public String getGuionHash() { return guionHash; }
    public String getTranscripcion() { return transcripcion; }
    public String getResumenEstructurado() { return resumenEstructurado; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public boolean isEsPrueba() { return esPrueba; }
    public void marcarPrueba(boolean prueba) { this.esPrueba = prueba; }
}
