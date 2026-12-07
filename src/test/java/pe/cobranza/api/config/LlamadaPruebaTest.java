package pe.cobranza.api.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import pe.cobranza.api.PruebaApi;
import pe.cobranza.api.cntsec.CntsecJdbc;
import pe.cobranza.api.deuda.DeudaRepository;
import pe.cobranza.api.promesa.PromesaCampanaRepository;
import pe.cobranza.api.promesa.PromesaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Llamada de prueba: con la cabecera X-Llamada-Prueba lo registrado queda marcado, el discador no ve sus
 * rellamadas, la validación no se escribe en AGENTEIATT01 y la promesa no cambia el estado de la deuda.
 */
class LlamadaPruebaTest extends PruebaApi {

    @Autowired
    CntsecJdbc cntsec;
    @Autowired
    DeudaRepository deudas;
    @Autowired
    PromesaRepository promesas;
    @Autowired
    PromesaCampanaRepository promesasCampana;

    private static final String CABECERA = LlamadaPrueba.CABECERA;

    @Test
    @DisplayName("Inicio y resultado con la cabecera quedan marcados como prueba; sin ella, no")
    void llamadaYResultadoMarcados() throws Exception {
        String callId = nuevoCallId();
        mvc.perform(postJson("/api/v1/llamadas", """
                        {"callId":"%s","documento":"45879632","telefono":"51987654321","perfil":"validador"}
                        """.formatted(callId)).header(CABECERA, "true"))
                .andExpect(status().isCreated());
        mvc.perform(postJson("/api/v1/llamadas/" + callId + "/resultado",
                        "{\"documento\":\"45879632\",\"tipificacion\":\"CONTACTO_VALIDADO\"}").header(CABECERA, "true"))
                .andExpect(status().isOk());

        mvc.perform(getJson("/api/v1/llamadas/" + callId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prueba").value(true))
                .andExpect(jsonPath("$.resultado.prueba").value(true));

        String normal = nuevoCallId();
        mvc.perform(postJson("/api/v1/llamadas", """
                        {"callId":"%s","documento":"45879632","telefono":"51987654321","perfil":"validador"}
                        """.formatted(normal)))
                .andExpect(status().isCreated());
        mvc.perform(getJson("/api/v1/llamadas/" + normal))
                .andExpect(jsonPath("$.prueba").value(false));
    }

    @Test
    @DisplayName("El campo prueba del inicio también marca la llamada")
    void inicioConCampoPrueba() throws Exception {
        String callId = nuevoCallId();
        mvc.perform(postJson("/api/v1/llamadas", """
                        {"callId":"%s","documento":"45879632","telefono":"51987654321","perfil":"validador","prueba":true}
                        """.formatted(callId)))
                .andExpect(status().isCreated());
        mvc.perform(getJson("/api/v1/llamadas/" + callId))
                .andExpect(jsonPath("$.prueba").value(true));
    }

    @Test
    @DisplayName("La validación de una llamada de prueba responde 201 sin escribir en AGENTEIATT01")
    void validacionDePruebaNoEscribeEnCntsec() throws Exception {
        String callId = nuevoCallId();
        mvc.perform(postJson("/api/v1/telefonos/validacion", """
                        {"documento":"45879632","telefono":"51987654321","resultado":"CONTACTO_VALIDADO","callId":"%s",
                         "duracionSegundos":30}
                        """.formatted(callId)).header(CABECERA, "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.validacionId").doesNotExist())
                .andExpect(jsonPath("$.esCliente").value(true))
                .andExpect(jsonPath("$.duracionSegundos").value(30));

        Integer filas = cntsec.sql().sql("SELECT COUNT(*) FROM AGENTEIATT01 WHERE TT01SCALLID = :callId")
                .param("callId", callId).query(Integer.class).single();
        assertThat(filas).isZero();
    }

    @Test
    @DisplayName("Las rellamadas de prueba no salen en el listado del discador, salvo incluirPruebas=true")
    void rellamadaDePruebaExcluidaDelListado() throws Exception {
        String callId = nuevoCallId();
        String fecha = LocalDateTime.now().plusDays(3).withNano(0).toString();
        mvc.perform(postJson("/api/v1/rellamadas", """
                        {"documento":"70123456","fechaHora":"%s","motivo":"prueba","callId":"%s"}
                        """.formatted(fecha, callId)).header(CABECERA, "true"))
                .andExpect(status().isOk());

        mvc.perform(getJson("/api/v1/rellamadas?pendientes=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].callId", not(hasItem(callId))));
        mvc.perform(getJson("/api/v1/rellamadas?pendientes=true&incluirPruebas=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.callId == '" + callId + "')].prueba", hasItem(true)));
    }

    @Test
    @DisplayName("La promesa de una llamada de prueba queda marcada y la deuda sigue VIGENTE")
    void promesaDePruebaNoCambiaLaDeuda() throws Exception {
        String callId = nuevoCallId();
        mvc.perform(postJson("/api/v1/promesas", """
                        {"documento":"70123456","deudaId":2,"cuotas":1,"fechaPrimerPago":"%s","callId":"%s"}
                        """.formatted(LocalDate.now().plusDays(1), callId)).header(CABECERA, "true"))
                .andExpect(status().isOk());

        assertThat(deudas.findById(2L).orElseThrow().getEstado()).isEqualTo("VIGENTE");
        assertThat(promesas.findAll()).filteredOn(p -> callId.equals(p.getCallId()))
                .singleElement().satisfies(p -> assertThat(p.isEsPrueba()).isTrue());
    }

    @Test
    @DisplayName("La promesa sobre la campaña de una llamada de prueba queda marcada")
    void promesaCampanaDePruebaMarcada() throws Exception {
        String callId = nuevoCallId();
        mvc.perform(postJson("/api/v1/promesas/campana", """
                        {"documento":"45879632","deudaId":101,"cuotas":1,"fechaPrimerPago":"%s","callId":"%s"}
                        """.formatted(LocalDate.now().plusDays(1), callId)).header(CABECERA, "true"))
                .andExpect(status().isOk());

        assertThat(promesasCampana.findAll()).filteredOn(p -> callId.equals(p.getCallId()))
                .singleElement().satisfies(p -> assertThat(p.isEsPrueba()).isTrue());
    }
}
