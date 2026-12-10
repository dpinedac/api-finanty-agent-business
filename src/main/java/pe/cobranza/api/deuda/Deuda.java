package pe.cobranza.api.deuda;

import jakarta.persistence.*;
import pe.cobranza.api.cliente.Cliente;

import java.math.BigDecimal;

@Entity
@Table(name = "TM_DEUDA")
public class Deuda {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "iClienteId")
    private Cliente cliente;
    @Column(name = "vProducto")
    private String producto;
    @Column(name = "vEntidadOrigen")
    private String entidadOrigen;
    @Column(name = "nSaldoCapital", precision = 12, scale = 2)
    private BigDecimal saldoCapital;
    @Column(name = "nSaldoTotal", precision = 12, scale = 2)
    private BigDecimal saldoTotal;
    @Column(name = "iDiasMora")
    private int diasMora;
    /** VIGENTE, CON_PROMESA, PAGADA */
    @Column(name = "vEstado")
    private String estado;

    public Long getId() { return id; }
    public Cliente getCliente() { return cliente; }
    public String getProducto() { return producto; }
    public String getEntidadOrigen() { return entidadOrigen; }
    public BigDecimal getSaldoCapital() { return saldoCapital; }
    public BigDecimal getSaldoTotal() { return saldoTotal; }
    public int getDiasMora() { return diasMora; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}
