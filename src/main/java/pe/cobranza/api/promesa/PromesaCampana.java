package pe.cobranza.api.promesa;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Promesa de pago sobre la campaña de CobraTwo de una deuda. La deuda y la campaña viven en CNTSEC: aquí solo
 * quedan sus identificadores y los montos que el servidor calculó al registrar la promesa.
 */
@Entity
@Table(name = "TT_PROMESA_CAMPANA")
public class PromesaCampana {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @Column(name = "vDocumento", nullable = false, length = 15)
    private String documento;
    /** TM15NDEUID de CobraTwo. */
    @Column(name = "iDeudaId", nullable = false)
    private long deudaId;
    @Column(name = "iOperacion")
    private Long operacion;
    /** TM16NCPNID de CobraTwo. */
    @Column(name = "iCampanaId", nullable = false)
    private int campanaId;
    @Column(name = "vMoneda", nullable = false, length = 10)
    private String moneda;
    @Column(name = "iCuotas", nullable = false)
    private int cuotas;
    @Column(name = "nMontoTotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoTotal;
    @Column(name = "nMontoCuota", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoCuota;
    @Column(name = "dFechaPrimerPago", nullable = false)
    private LocalDate fechaPrimerPago;
    @Column(name = "vCallId")
    private String callId;
    /** Parte de una llamada de prueba (cabecera X-Llamada-Prueba): se excluye de reportes y lecturas. */
    @Column(name = "bEsPrueba", nullable = false)
    private boolean esPrueba = false;
    @Column(name = "dCreadaEn")
    private LocalDateTime creadaEn = LocalDateTime.now();

    protected PromesaCampana() {}

    public PromesaCampana(String documento, long deudaId, Long operacion, int campanaId, String moneda, int cuotas,
                          BigDecimal montoTotal, BigDecimal montoCuota, LocalDate fechaPrimerPago, String callId) {
        this.documento = documento;
        this.deudaId = deudaId;
        this.operacion = operacion;
        this.campanaId = campanaId;
        this.moneda = moneda;
        this.cuotas = cuotas;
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
