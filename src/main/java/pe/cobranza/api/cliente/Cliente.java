package pe.cobranza.api.cliente;

import jakarta.persistence.*;

@Entity
@Table(name = "TM_CLIENTE")
public class Cliente {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iId")
    private Long id;
    @Column(name = "vDocumento", nullable = false, unique = true, length = 15)
    private String documento;
    @Column(name = "vNombres")
    private String nombres;
    @Column(name = "vApellidos")
    private String apellidos;
    @Column(name = "vTelefono")
    private String telefono;
    /** Dato de control para validar identidad por teléfono. */
    @Column(name = "iAnioNacimiento")
    private Integer anioNacimiento;

    public Long getId() { return id; }
    public String getDocumento() { return documento; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public String getTelefono() { return telefono; }
    public Integer getAnioNacimiento() { return anioNacimiento; }
}
