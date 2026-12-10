package pe.cobranza.api.llamada;

import jakarta.persistence.*;
import org.hibernate.annotations.Nationalized;
import java.time.LocalDateTime;

/** Herramienta ejecutada por el agente durante la llamada, con sus argumentos y su respuesta en JSON. */
@Entity
@Table(name = "TT_EVENTO_LLAMADA", indexes = @Index(name = "IX_TT_EVENTO_LLAMADA_vCallId", columnList = "vCallId"))
public class EventoLlamada {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @Column(name = "vCallId", nullable = false, length = 64)
    private String callId;
    @Column(name = "vHerramienta", nullable = false, length = 100)
    private String herramienta;
    /** JSON serializado tal como lo envió el agente. */
    @Lob
    @Nationalized // nvarchar(max) en specs/sql/fntagent/01_crear_tablas_fntagent.sql
    @Column(name = "vArgumentos")
    private String argumentos;
    /** JSON serializado tal como lo envió el agente. */
    @Lob
    @Nationalized // nvarchar(max) en specs/sql/fntagent/01_crear_tablas_fntagent.sql
    @Column(name = "vRespuesta")
    private String respuesta;
    /** Momento de la ejecución (columna propia para no usar la palabra reservada TIMESTAMP). */
    @Column(name = "dOcurridoEn", nullable = false)
    private LocalDateTime ocurridoEn;

    protected EventoLlamada() {}

    public EventoLlamada(String callId, String herramienta, String argumentos, String respuesta, LocalDateTime ocurridoEn) {
        this.callId = callId;
        this.herramienta = herramienta;
        this.argumentos = argumentos;
        this.respuesta = respuesta;
        this.ocurridoEn = ocurridoEn;
    }

    public Long getId() { return id; }
    public String getCallId() { return callId; }
    public String getHerramienta() { return herramienta; }
    public String getArgumentos() { return argumentos; }
    public String getRespuesta() { return respuesta; }
    public LocalDateTime getOcurridoEn() { return ocurridoEn; }
}
