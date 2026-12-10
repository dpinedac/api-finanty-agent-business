package pe.cobranza.api.rellamada;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "TT_RELLAMADA")
public class Rellamada {
    /** PENDIENTE hasta que el discador la tome; PROGRAMADA se reserva para un endpoint aditivo futuro. */
    public enum Estado { PENDIENTE, PROGRAMADA }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @Column(name = "vDocumento")
    private String documento;
    @Column(name = "dFechaHora")
    private LocalDateTime fechaHora;
    @Column(name = "vMotivo")
    private String motivo;
    @Column(name = "vCallId")
    private String callId;
    @Enumerated(EnumType.STRING)
    @Column(name = "vEstado", nullable = false, length = 20)
    private Estado estado = Estado.PENDIENTE;
    @Column(name = "dCreadaEn")
    private LocalDateTime creadaEn = LocalDateTime.now();
    /** Parte de una llamada de prueba (cabecera X-Llamada-Prueba): se excluye de reportes y lecturas. */
    @Column(name = "bEsPrueba", nullable = false)
    private boolean esPrueba = false;

    protected Rellamada() {}

    public Rellamada(String documento, LocalDateTime fechaHora, String motivo, String callId) {
        this.documento = documento;
        this.fechaHora = fechaHora;
        this.motivo = motivo;
        this.callId = callId;
    }

    public Long getId() { return id; }
    public String getDocumento() { return documento; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getMotivo() { return motivo; }
    public String getCallId() { return callId; }
    public Estado getEstado() { return estado; }
    public LocalDateTime getCreadaEn() { return creadaEn; }

    public boolean isEsPrueba() { return esPrueba; }
    public void marcarPrueba(boolean prueba) { this.esPrueba = prueba; }
}
