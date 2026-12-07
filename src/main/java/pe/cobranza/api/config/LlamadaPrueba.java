package pe.cobranza.api.config;

/**
 * Llamada de prueba: la origina un supervisor desde el discador ("Llamada de prueba" en el detalle de una campaña
 * IA) y agent-voice la marca con la cabecera {@value #CABECERA} en cada escritura. Lo que se registra queda con
 * {@code es_prueba = 1} para excluirlo de reportes y lecturas del discador, y no se modifican datos del cliente:
 * no se escribe en AGENTEIATT01 (CNTSEC) ni cambia el estado de la deuda.
 */
public final class LlamadaPrueba {

    /** Cabecera opcional; {@code true} marca la petición como parte de una llamada de prueba. */
    public static final String CABECERA = "X-Llamada-Prueba";

    private LlamadaPrueba() {}
}
