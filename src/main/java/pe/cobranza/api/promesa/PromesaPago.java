package pe.cobranza.api.promesa;

import jakarta.persistence.*;
import pe.cobranza.api.deuda.Deuda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "TT_PROMESA_PAGO")
public class PromesaPago {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "iDeudaId")
    private Deuda deuda;
    @Column(name = "iCuotas")
    private int cuotas;
    @Column(name = "iPorcentajeDescuento")
    private int porcentajeDescuento;
    @Column(name = "nMontoTotal", precision = 12, scale = 2)
    private BigDecimal montoTotal;
    @Column(name = "nMontoCuota", precision = 12, scale = 2)
    private BigDecimal montoCuota;
    @Column(name = "dFechaPrimerPago")
    private LocalDate fechaPrimerPago;
    @Column(name = "vCallId")
    private String callId;
    /** Parte de una llamada de prueba (cabecera X-Llamada-Prueba): se excluye de reportes y lecturas. */
    @Column(name = "bEsPrueba", nullable = false)
    private boolean esPrueba = false;
    @Column(name = "dCreadaEn")
    private LocalDateTime creadaEn = LocalDateTime.now();

    protected PromesaPago() {}

    public PromesaPago(Deuda deuda, int cuotas, int porcentajeDescuento, BigDecimal montoTotal,
                       BigDecimal montoCuota, LocalDate fechaPrimerPago, String callId) {
        this.deuda = deuda;
        this.cuotas = cuotas;
        this.porcentajeDescuento = porcentajeDescuento;
        this.montoTotal = montoTotal;
        this.montoCuota = montoCuota;
        this.fechaPrimerPago = fechaPrimerPago;
        this.callId = callId;
    }

    public Long getId() { return id; }
    public String getCallId() { return callId; }

    public boolean isEsPrueba() { return esPrueba; }
    public void marcarPrueba(boolean prueba) { this.esPrueba = prueba; }
}
