package pe.cobranza.api.telefono;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Validación de identidad de una llamada del perfil validador: tabla TT_VALIDACION_LLAMADA de FNTAgent
 * (reemplaza a CNTSEC.dbo.AGENTEIATT01). Guarda documento, teléfono, fechas de la llamada, duración,
 * si es o no el cliente, resultado y resumen. Un callId solo se registra una vez.
 */
@Entity
@Table(name = "TT_VALIDACION_LLAMADA")
public class ValidacionLlamada {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;

    @Column(name = "vCallId", nullable = false, unique = true, length = 64)
    private String callId;

    @Column(name = "vDocumento", nullable = false, length = 20)
    private String documento;

    @Column(name = "vTelefono", nullable = false, length = 20)
    private String telefono;

    /** Fecha y hora en que contestó. */
    @Column(name = "dInicio", nullable = false)
    private LocalDateTime inicio;

    /** Fecha y hora en que colgó. */
    @Column(name = "dFin")
    private LocalDateTime fin;

    @Column(name = "iDuracionSeg")
    private Integer duracionSegundos;

    @Column(name = "bEsCliente", nullable = false)
    private boolean esCliente;

    @Enumerated(EnumType.STRING)
    @Column(name = "vResultado", nullable = false, length = 30)
    private ValidacionTelefono.Resultado resultado;

    @Column(name = "vResumen", length = 2000)
    private String resumen;

    @Column(name = "dRegistro", nullable = false)
    private LocalDateTime registro = LocalDateTime.now();

    protected ValidacionLlamada() {}

    public ValidacionLlamada(ValidacionTelefono v) {
        this.callId = v.callId();
        this.documento = v.documento();
        this.telefono = v.telefono();
        this.inicio = v.inicioLlamada();
        this.fin = v.finLlamada();
        this.duracionSegundos = v.duracionSegundos();
        this.esCliente = v.esCliente();
        this.resultado = v.resultado();
        this.resumen = v.resumen();
    }

    public Long getId() { return id; }
    public String getCallId() { return callId; }
    public String getDocumento() { return documento; }
    public String getTelefono() { return telefono; }
    public LocalDateTime getInicio() { return inicio; }
    public LocalDateTime getFin() { return fin; }
    public Integer getDuracionSegundos() { return duracionSegundos; }
    public boolean isEsCliente() { return esCliente; }
    public ValidacionTelefono.Resultado getResultado() { return resultado; }
    public String getResumen() { return resumen; }
    public LocalDateTime getRegistro() { return registro; }
}
