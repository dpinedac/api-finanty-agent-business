-- Tablas PROPIAS de business-api en SQL Server: esquema `agenteia` de la BD CNTSEC
-- (desarrollo FNTSRVD4; producción FNTSRV17). Separadas de las tablas de CobraTwo (dbo), que la API solo lee.
-- Orden de ejecución: 1) este archivo (esquema_propio.sql), 2) config_agente.sql (depósito de configuración
-- del agente, mismo esquema). Ambos crean el esquema si no existe.
-- Idempotente (IF OBJECT_ID ... IS NULL), al estilo de AGENTEIATT01.sql. Ejecutar una vez por servidor.
--
-- La API no toca el esquema (ddl-auto: none) y GuardaEsquema aborta si alguien
-- configura create-drop fuera de H2. Por eso las tablas y columnas de aquí deben coincidir una a una con las
-- entidades JPA de pe.cobranza.api (nombres en snake_case por CamelCaseToUnderscoresNamingStrategy).
-- La prueba EsquemaPropioSqlServerTest ejecuta este script en H2 (MODE=MSSQLServer) y valida el esquema con
-- Hibernate (ddl-auto validate). Diferencias conocidas que la prueba salta de forma acotada:
--   * H2 no tiene control de flujo T-SQL: la prueba quita las guardas `IF OBJECT_ID(...) IS NULL`, `BEGIN` y `END;`
--     y la creación del esquema (`IF SCHEMA_ID(...)` + `EXEC`), que hace ella misma,
--     y ejecuta el resto tal cual. Todo lo demás debe ser aceptado por H2 sin cambios.
-- Tipos: nvarchar para texto, datetime2 para fecha y hora, nvarchar(max) para JSON y textos largos,
-- numeric(12,2) para montos; coinciden con lo que Hibernate genera para estas entidades en SQL Server.
-- Los catálogos (perfil, estado, tipificacion) los valida la API con sus enums (400 si el valor no existe);
-- no se ponen CHECK para no tener que alterar la tabla cada vez que el catálogo crece de forma aditiva.
-- Datos sintéticos de data.sql: solo en H2 (pruebas y arranque sin perfil); aquí las tablas nacen vacías.

-- Esquema `agenteia` (BD CNTSEC): se crea si no existe. CREATE SCHEMA debe ir solo en su lote, por eso EXEC.
IF SCHEMA_ID('agenteia') IS NULL
    EXEC('CREATE SCHEMA agenteia');

-- ---------------------------------------------------------------------------------------------------------
-- cliente / deuda / promesa_pago: datos de negociación (entidades Cliente, Deuda, PromesaPago)
-- ---------------------------------------------------------------------------------------------------------
IF OBJECT_ID('agenteia.cliente') IS NULL
BEGIN
    CREATE TABLE agenteia.cliente (
        id              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_cliente PRIMARY KEY,
        documento       NVARCHAR(15)  NOT NULL CONSTRAINT UQ_cliente_documento UNIQUE,
        nombres         NVARCHAR(255) NULL,
        apellidos       NVARCHAR(255) NULL,
        telefono        NVARCHAR(255) NULL,
        anio_nacimiento INT           NULL      -- dato de control para validar identidad
    );
END;

IF OBJECT_ID('agenteia.deuda') IS NULL
BEGIN
    CREATE TABLE agenteia.deuda (
        id              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_deuda PRIMARY KEY,
        cliente_id      BIGINT        NOT NULL CONSTRAINT FK_deuda_cliente REFERENCES agenteia.cliente (id),
        producto        NVARCHAR(255) NULL,
        entidad_origen  NVARCHAR(255) NULL,
        saldo_capital   NUMERIC(12,2) NULL,
        saldo_total     NUMERIC(12,2) NULL,
        dias_mora       INT           NOT NULL,
        estado          NVARCHAR(255) NULL      -- VIGENTE | CON_PROMESA | PAGADA
    );
    CREATE INDEX IX_deuda_cliente ON agenteia.deuda (cliente_id);
END;

IF OBJECT_ID('agenteia.promesa_pago') IS NULL
BEGIN
    CREATE TABLE agenteia.promesa_pago (
        id                   BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_promesa_pago PRIMARY KEY,
        deuda_id             BIGINT        NOT NULL CONSTRAINT FK_promesa_pago_deuda REFERENCES agenteia.deuda (id),
        cuotas               INT           NOT NULL,
        porcentaje_descuento INT           NOT NULL,
        monto_total          NUMERIC(12,2) NULL,
        monto_cuota          NUMERIC(12,2) NULL,
        fecha_primer_pago    DATE          NULL,
        call_id              NVARCHAR(255) NULL,  -- correlación con la llamada del discador
        creada_en            DATETIME2     NULL,
        es_prueba            BIT DEFAULT 0 NOT NULL   -- 1 = llamada de prueba (cabecera X-Llamada-Prueba)
    );
    CREATE INDEX IX_promesa_pago_deuda ON agenteia.promesa_pago (deuda_id);
    CREATE INDEX IX_promesa_pago_call_id ON agenteia.promesa_pago (call_id);
END;

-- promesa_campana: promesa sobre la campaña de CobraTwo de la deuda (entidad PromesaCampana). La deuda y la
-- campaña viven en CNTSEC; aquí solo van sus identificadores y los montos calculados al registrar.
IF OBJECT_ID('agenteia.promesa_campana') IS NULL
BEGIN
    CREATE TABLE agenteia.promesa_campana (
        id                BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_promesa_campana PRIMARY KEY,
        documento         NVARCHAR(15)  NOT NULL,
        deuda_id          BIGINT        NOT NULL,  -- TM15NDEUID de CobraTwo
        operacion         BIGINT        NULL,
        campana_id        INT           NOT NULL,  -- TM16NCPNID de CobraTwo
        moneda            NVARCHAR(10)  NOT NULL,  -- SOLES | DOLARES | OTRA
        cuotas            INT           NOT NULL,
        monto_total       NUMERIC(12,2) NOT NULL,
        monto_cuota       NUMERIC(12,2) NOT NULL,
        fecha_primer_pago DATE          NOT NULL,
        call_id           NVARCHAR(255) NULL,      -- correlación con la llamada del discador
        creada_en         DATETIME2     NULL,
        es_prueba         BIT DEFAULT 0 NOT NULL   -- 1 = llamada de prueba (cabecera X-Llamada-Prueba)
    );
    CREATE INDEX IX_promesa_campana_documento ON agenteia.promesa_campana (documento);
    CREATE INDEX IX_promesa_campana_call_id ON agenteia.promesa_campana (call_id);
END;

-- ---------------------------------------------------------------------------------------------------------
-- llamada / evento_llamada / resultado_llamada: ciclo de vida de la llamada con agente IA
-- (entidades Llamada, EventoLlamada, ResultadoLlamada). Se correlacionan por call_id, sin FK entre ellas:
-- el resultado puede llegar sin inicio registrado (compatibilidad con la fase 1).
-- ---------------------------------------------------------------------------------------------------------
IF OBJECT_ID('agenteia.llamada') IS NULL
BEGIN
    CREATE TABLE agenteia.llamada (
        id          BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_llamada PRIMARY KEY,
        call_id     NVARCHAR(64)  NOT NULL CONSTRAINT UQ_llamada_call_id UNIQUE,  -- uuid_llamada del discador
        documento   NVARCHAR(15)  NOT NULL,
        telefono    NVARCHAR(20)  NOT NULL,
        perfil      NVARCHAR(20)  NOT NULL,   -- VALIDADOR | SEGUIMIENTO | NEGOCIADOR
        campana     NVARCHAR(100) NULL,
        guion_hash  NVARCHAR(64)  NULL,
        inicio      DATETIME2     NOT NULL,
        fin         DATETIME2     NULL,        -- se fija al registrar el resultado
        es_prueba   BIT DEFAULT 0 NOT NULL   -- 1 = llamada de prueba (cabecera X-Llamada-Prueba)
    );
    CREATE INDEX IX_llamada_documento ON agenteia.llamada (documento, inicio);
END;

IF OBJECT_ID('agenteia.evento_llamada') IS NULL
BEGIN
    CREATE TABLE agenteia.evento_llamada (
        id           BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_evento_llamada PRIMARY KEY,
        call_id      NVARCHAR(64)  NOT NULL,
        herramienta  NVARCHAR(100) NOT NULL,
        argumentos   NVARCHAR(MAX) NULL,      -- JSON tal como lo envió el agente
        respuesta    NVARCHAR(MAX) NULL,      -- JSON tal como lo envió el agente
        ocurrido_en  DATETIME2     NOT NULL
    );
    CREATE INDEX ix_evento_llamada_call_id ON agenteia.evento_llamada (call_id);  -- mismo nombre que en la entidad
END;

IF OBJECT_ID('agenteia.resultado_llamada') IS NULL
BEGIN
    CREATE TABLE agenteia.resultado_llamada (
        id                   BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_resultado_llamada PRIMARY KEY,
        call_id              NVARCHAR(255)  NULL,
        documento            NVARCHAR(255)  NULL,
        tipificacion         NVARCHAR(255)  NULL,  -- catálogo Tipificacion (13 valores, crece de forma aditiva)
        resumen              NVARCHAR(2000) NULL,
        guion_hash           NVARCHAR(64)   NULL,
        transcripcion        NVARCHAR(MAX)  NULL,  -- conversación completa
        resumen_estructurado NVARCHAR(MAX)  NULL,  -- JSON definido por cada perfil
        creado_en            DATETIME2      NULL,
        es_prueba            BIT DEFAULT 0 NOT NULL   -- 1 = llamada de prueba (cabecera X-Llamada-Prueba)
    );
    CREATE INDEX IX_resultado_llamada_call_id ON agenteia.resultado_llamada (call_id);
    CREATE INDEX IX_resultado_llamada_documento ON agenteia.resultado_llamada (documento, creado_en);
END;

-- ---------------------------------------------------------------------------------------------------------
-- rellamada: agendadas por el agente y leídas por back-discador (entidad Rellamada)
-- ---------------------------------------------------------------------------------------------------------
IF OBJECT_ID('agenteia.rellamada') IS NULL
BEGIN
    CREATE TABLE agenteia.rellamada (
        id          BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_rellamada PRIMARY KEY,
        documento   NVARCHAR(255) NULL,
        fecha_hora  DATETIME2     NULL,
        motivo      NVARCHAR(255) NULL,
        call_id     NVARCHAR(255) NULL,
        estado      NVARCHAR(20)  NOT NULL,   -- PENDIENTE | PROGRAMADA
        creada_en   DATETIME2     NULL,
        es_prueba   BIT DEFAULT 0 NOT NULL   -- 1 = llamada de prueba (cabecera X-Llamada-Prueba)
    );
    CREATE INDEX IX_rellamada_estado_fecha ON agenteia.rellamada (estado, fecha_hora);
    CREATE INDEX IX_rellamada_documento ON agenteia.rellamada (documento);
    CREATE INDEX IX_rellamada_call_id ON agenteia.rellamada (call_id);
END;
