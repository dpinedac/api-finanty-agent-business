-- Llamada de prueba (feature/llamada-prueba): columna es_prueba en las tablas que escribe una llamada con agente IA.
-- Para servidores donde esquema_propio.sql ya se ejecutó antes de esta versión (FNTSRVD4). En una instalación nueva
-- no hace falta: esquema_propio.sql ya crea las tablas con la columna.
-- Idempotente (IF COL_LENGTH ... IS NULL). Ejecutar una vez por servidor, ANTES de desplegar la API que la usa
-- (Hibernate la lee y la escribe; sin la columna, las inserciones fallan).
--
-- es_prueba = 1: la escribió una llamada de prueba (cabecera X-Llamada-Prueba que envía agent-voice cuando el
-- discador inicia la sesión con prueba=true). Las lecturas para el discador y los reportes la excluyen.

IF COL_LENGTH('agenteia.llamada', 'es_prueba') IS NULL
    ALTER TABLE agenteia.llamada ADD es_prueba BIT NOT NULL CONSTRAINT DF_llamada_es_prueba DEFAULT 0;

IF COL_LENGTH('agenteia.resultado_llamada', 'es_prueba') IS NULL
    ALTER TABLE agenteia.resultado_llamada ADD es_prueba BIT NOT NULL CONSTRAINT DF_resultado_llamada_es_prueba DEFAULT 0;

IF COL_LENGTH('agenteia.rellamada', 'es_prueba') IS NULL
    ALTER TABLE agenteia.rellamada ADD es_prueba BIT NOT NULL CONSTRAINT DF_rellamada_es_prueba DEFAULT 0;

IF COL_LENGTH('agenteia.promesa_pago', 'es_prueba') IS NULL
    ALTER TABLE agenteia.promesa_pago ADD es_prueba BIT NOT NULL CONSTRAINT DF_promesa_pago_es_prueba DEFAULT 0;

IF COL_LENGTH('agenteia.promesa_campana', 'es_prueba') IS NULL
    ALTER TABLE agenteia.promesa_campana ADD es_prueba BIT NOT NULL CONSTRAINT DF_promesa_campana_es_prueba DEFAULT 0;
