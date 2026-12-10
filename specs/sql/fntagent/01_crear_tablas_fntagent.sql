/* =====================================================================================================
   FNTAgent — Tablas del agente conversacional con IA (business-api)
   -----------------------------------------------------------------------------------------------------
   Servidores : FNTSRVD4 (desarrollo) y FNTSRV17 (producción)
   Base       : FNTAgent          Esquema: dbo
   Ejecuta    : DBA, una vez por servidor. Idempotente: si una tabla ya existe, no la toca.

   Nomenclatura
     Tablas : TM_<NOMBRE> maestras (incluye la configuración del agente) | TT_<NOMBRE> transaccionales
     Columnas: prefijo por tipo de dato + nombre en PascalCase
               i = INT / BIGINT · v = VARCHAR / NVARCHAR · d = DATE / DATETIME / DATETIME2
               n = NUMERIC · b = BIT

   Qué se le pide a la DBA
     1. Crear la base FNTAgent en ambos servidores (si no existe) y ejecutar este script en ella.
     2. Crear un login/usuario para la aplicación business-api con permisos de lectura y escritura
        en FNTAgent (db_datareader + db_datawriter). La aplicación NO crea ni altera tablas.
     3. Responder con: confirmación de ejecución en cada servidor, usuario y contraseña.

   Reemplaza al esquema `agenteia` de CNTSEC y a la tabla dbo.AGENTEIATT01 de CNTSEC (ahora
   TT_VALIDACION_LLAMADA). No se migran datos de esas tablas.
   ===================================================================================================== */

-- Paso opcional de la DBA (descomentar si la base aún no existe):
-- IF DB_ID('FNTAgent') IS NULL CREATE DATABASE FNTAgent;
-- GO

USE FNTAgent;
GO

/* -------------------------------------------------------------------------------------------------
   MAESTRAS
   ------------------------------------------------------------------------------------------------- */

-- Clientes de la negociación del agente (perfil negociador).
IF OBJECT_ID('dbo.TM_CLIENTE') IS NULL
BEGIN
    CREATE TABLE dbo.TM_CLIENTE (
        iId              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TM_CLIENTE PRIMARY KEY,
        vDocumento       NVARCHAR(15)  NOT NULL CONSTRAINT UQ_TM_CLIENTE_vDocumento UNIQUE,
        vNombres         NVARCHAR(255) NULL,
        vApellidos       NVARCHAR(255) NULL,
        vTelefono        NVARCHAR(255) NULL,
        iAnioNacimiento  INT           NULL      -- dato de control para validar identidad
    );
END;
GO

-- Deudas de la negociación del agente (perfil negociador).
IF OBJECT_ID('dbo.TM_DEUDA') IS NULL
BEGIN
    CREATE TABLE dbo.TM_DEUDA (
        iId              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TM_DEUDA PRIMARY KEY,
        iClienteId       BIGINT        NOT NULL CONSTRAINT FK_TM_DEUDA_TM_CLIENTE REFERENCES dbo.TM_CLIENTE (iId),
        vProducto        NVARCHAR(255) NULL,
        vEntidadOrigen   NVARCHAR(255) NULL,
        nSaldoCapital    NUMERIC(12,2) NULL,
        nSaldoTotal      NUMERIC(12,2) NULL,
        iDiasMora        INT           NOT NULL,
        vEstado          NVARCHAR(255) NULL      -- VIGENTE | CON_PROMESA | PAGADA
    );
    CREATE INDEX IX_TM_DEUDA_iClienteId ON dbo.TM_DEUDA (iClienteId);
END;
GO

-- Configuración del agente: versiones publicadas e inmutables por ámbito (global o perfil).
-- La vigente de un ámbito es la de mayor iNumero.
IF OBJECT_ID('dbo.TM_CONFIG_AGENTE_VERSION') IS NULL
BEGIN
    CREATE TABLE dbo.TM_CONFIG_AGENTE_VERSION (
        iId              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TM_CONFIG_AGENTE_VERSION PRIMARY KEY,
        vAmbito          NVARCHAR(32)  NOT NULL,   -- global | validador | seguimiento | negociador | informador | ...
        iNumero          INT           NOT NULL,   -- 1..n dentro del ámbito
        vAutor           NVARCHAR(100) NOT NULL,   -- usuario de la consola que publicó
        vComentario      NVARCHAR(500) NULL,       -- qué cambió en esta versión
        dFecha           DATETIME2     NOT NULL,   -- fecha de publicación
        CONSTRAINT UQ_TM_CONFIG_AGENTE_VERSION UNIQUE (vAmbito, iNumero)
    );
END;
GO

-- Archivos de cada versión (prompt.md, guion.json, config.yaml, global.yaml).
IF OBJECT_ID('dbo.TM_CONFIG_AGENTE_VERSION_ARCHIVO') IS NULL
BEGIN
    CREATE TABLE dbo.TM_CONFIG_AGENTE_VERSION_ARCHIVO (
        iVersionId       BIGINT        NOT NULL CONSTRAINT FK_TM_CONFIG_AGENTE_VERSION_ARCHIVO
                                       REFERENCES dbo.TM_CONFIG_AGENTE_VERSION (iId) ON DELETE CASCADE,
        vNombre          NVARCHAR(32)  NOT NULL,
        vContenido       NVARCHAR(MAX) NOT NULL,
        CONSTRAINT PK_TM_CONFIG_AGENTE_VERSION_ARCHIVO PRIMARY KEY (iVersionId, vNombre)
    );
END;
GO

-- Configuración del agente: borrador en edición por ámbito (uno por ámbito).
IF OBJECT_ID('dbo.TM_CONFIG_AGENTE_BORRADOR') IS NULL
BEGIN
    CREATE TABLE dbo.TM_CONFIG_AGENTE_BORRADOR (
        vAmbito          NVARCHAR(32)  NOT NULL CONSTRAINT PK_TM_CONFIG_AGENTE_BORRADOR PRIMARY KEY,
        vAutor           NVARCHAR(100) NOT NULL,
        vComentario      NVARCHAR(500) NULL,
        dFecha           DATETIME2     NOT NULL    -- último guardado
    );
END;
GO

-- Archivos del borrador.
IF OBJECT_ID('dbo.TM_CONFIG_AGENTE_BORRADOR_ARCHIVO') IS NULL
BEGIN
    CREATE TABLE dbo.TM_CONFIG_AGENTE_BORRADOR_ARCHIVO (
        vAmbito          NVARCHAR(32)  NOT NULL CONSTRAINT FK_TM_CONFIG_AGENTE_BORRADOR_ARCHIVO
                                       REFERENCES dbo.TM_CONFIG_AGENTE_BORRADOR (vAmbito) ON DELETE CASCADE,
        vNombre          NVARCHAR(32)  NOT NULL,
        vContenido       NVARCHAR(MAX) NOT NULL,
        CONSTRAINT PK_TM_CONFIG_AGENTE_BORRADOR_ARCHIVO PRIMARY KEY (vAmbito, vNombre)
    );
END;
GO

/* -------------------------------------------------------------------------------------------------
   TRANSACCIONALES
   ------------------------------------------------------------------------------------------------- */

-- Llamadas atendidas por el agente (una por llamada del discador).
IF OBJECT_ID('dbo.TT_LLAMADA') IS NULL
BEGIN
    CREATE TABLE dbo.TT_LLAMADA (
        iId              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TT_LLAMADA PRIMARY KEY,
        vCallId          NVARCHAR(64)  NOT NULL CONSTRAINT UQ_TT_LLAMADA_vCallId UNIQUE,  -- uuid de la llamada en el discador
        vDocumento       NVARCHAR(15)  NOT NULL,
        vTelefono        NVARCHAR(20)  NOT NULL,
        vPerfil          NVARCHAR(20)  NOT NULL,   -- VALIDADOR | SEGUIMIENTO | NEGOCIADOR | INFORMADOR
        vCampana         NVARCHAR(100) NULL,
        vGuionHash       NVARCHAR(64)  NULL,
        dInicio          DATETIME2     NOT NULL,
        dFin             DATETIME2     NULL,       -- se fija al registrar el resultado
        bEsPrueba        BIT           NOT NULL CONSTRAINT DF_TT_LLAMADA_bEsPrueba DEFAULT 0   -- 1 = llamada de prueba
    );
    CREATE INDEX IX_TT_LLAMADA_vDocumento ON dbo.TT_LLAMADA (vDocumento, dInicio);
END;
GO

-- Herramientas que ejecutó el agente durante la llamada.
IF OBJECT_ID('dbo.TT_EVENTO_LLAMADA') IS NULL
BEGIN
    CREATE TABLE dbo.TT_EVENTO_LLAMADA (
        iId              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TT_EVENTO_LLAMADA PRIMARY KEY,
        vCallId          NVARCHAR(64)  NOT NULL,
        vHerramienta     NVARCHAR(100) NOT NULL,
        vArgumentos      NVARCHAR(MAX) NULL,       -- JSON tal como lo envió el agente
        vRespuesta       NVARCHAR(MAX) NULL,       -- JSON tal como lo envió el agente
        dOcurridoEn      DATETIME2     NOT NULL
    );
    CREATE INDEX IX_TT_EVENTO_LLAMADA_vCallId ON dbo.TT_EVENTO_LLAMADA (vCallId);
END;
GO

-- Resultado de la llamada: tipificación, resumen y transcripción.
IF OBJECT_ID('dbo.TT_RESULTADO_LLAMADA') IS NULL
BEGIN
    CREATE TABLE dbo.TT_RESULTADO_LLAMADA (
        iId                  BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TT_RESULTADO_LLAMADA PRIMARY KEY,
        vCallId              NVARCHAR(255)  NULL,
        vDocumento           NVARCHAR(255)  NULL,
        vTipificacion        NVARCHAR(255)  NULL,  -- catálogo de tipificaciones del agente
        vResumen             NVARCHAR(2000) NULL,
        vGuionHash           NVARCHAR(64)   NULL,
        vTranscripcion       NVARCHAR(MAX)  NULL,  -- conversación completa
        vResumenEstructurado NVARCHAR(MAX)  NULL,  -- JSON definido por cada perfil
        dCreadoEn            DATETIME2      NULL,
        bEsPrueba            BIT            NOT NULL CONSTRAINT DF_TT_RESULTADO_LLAMADA_bEsPrueba DEFAULT 0
    );
    CREATE INDEX IX_TT_RESULTADO_LLAMADA_vCallId ON dbo.TT_RESULTADO_LLAMADA (vCallId);
    CREATE INDEX IX_TT_RESULTADO_LLAMADA_vDocumento ON dbo.TT_RESULTADO_LLAMADA (vDocumento, dCreadoEn);
END;
GO

-- Rellamadas agendadas por el agente (las lee el discador).
IF OBJECT_ID('dbo.TT_RELLAMADA') IS NULL
BEGIN
    CREATE TABLE dbo.TT_RELLAMADA (
        iId              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TT_RELLAMADA PRIMARY KEY,
        vDocumento       NVARCHAR(255) NULL,
        dFechaHora       DATETIME2     NULL,
        vMotivo          NVARCHAR(255) NULL,
        vCallId          NVARCHAR(255) NULL,
        vEstado          NVARCHAR(20)  NOT NULL,   -- PENDIENTE | PROGRAMADA
        dCreadaEn        DATETIME2     NULL,
        bEsPrueba        BIT           NOT NULL CONSTRAINT DF_TT_RELLAMADA_bEsPrueba DEFAULT 0
    );
    CREATE INDEX IX_TT_RELLAMADA_vEstado_dFechaHora ON dbo.TT_RELLAMADA (vEstado, dFechaHora);
    CREATE INDEX IX_TT_RELLAMADA_vDocumento ON dbo.TT_RELLAMADA (vDocumento);
    CREATE INDEX IX_TT_RELLAMADA_vCallId ON dbo.TT_RELLAMADA (vCallId);
END;
GO

-- Promesas de pago de la negociación del agente (perfil negociador).
IF OBJECT_ID('dbo.TT_PROMESA_PAGO') IS NULL
BEGIN
    CREATE TABLE dbo.TT_PROMESA_PAGO (
        iId                  BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TT_PROMESA_PAGO PRIMARY KEY,
        iDeudaId             BIGINT        NOT NULL CONSTRAINT FK_TT_PROMESA_PAGO_TM_DEUDA REFERENCES dbo.TM_DEUDA (iId),
        iCuotas              INT           NOT NULL,
        iPorcentajeDescuento INT           NOT NULL,
        nMontoTotal          NUMERIC(12,2) NULL,
        nMontoCuota          NUMERIC(12,2) NULL,
        dFechaPrimerPago     DATE          NULL,
        vCallId              NVARCHAR(255) NULL,   -- correlación con la llamada del discador
        dCreadaEn            DATETIME2     NULL,
        bEsPrueba            BIT           NOT NULL CONSTRAINT DF_TT_PROMESA_PAGO_bEsPrueba DEFAULT 0
    );
    CREATE INDEX IX_TT_PROMESA_PAGO_iDeudaId ON dbo.TT_PROMESA_PAGO (iDeudaId);
    CREATE INDEX IX_TT_PROMESA_PAGO_vCallId ON dbo.TT_PROMESA_PAGO (vCallId);
END;
GO

-- Promesas de pago sobre la oferta de campaña de CobraTwo.
IF OBJECT_ID('dbo.TT_PROMESA_CAMPANA') IS NULL
BEGIN
    CREATE TABLE dbo.TT_PROMESA_CAMPANA (
        iId                  BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TT_PROMESA_CAMPANA PRIMARY KEY,
        vDocumento           NVARCHAR(15)  NOT NULL,
        iDeudaId             BIGINT        NOT NULL,   -- id de la deuda en CobraTwo (sin FK: otra base)
        iOperacion           BIGINT        NULL,
        iCampanaId           INT           NOT NULL,   -- id de la campaña en CobraTwo (sin FK: otra base)
        vMoneda              NVARCHAR(10)  NOT NULL,   -- SOLES | DOLARES | OTRA
        iCuotas              INT           NOT NULL,
        nMontoTotal          NUMERIC(12,2) NOT NULL,
        nMontoCuota          NUMERIC(12,2) NOT NULL,
        dFechaPrimerPago     DATE          NOT NULL,
        vCallId              NVARCHAR(255) NULL,
        dCreadaEn            DATETIME2     NULL,
        bEsPrueba            BIT           NOT NULL CONSTRAINT DF_TT_PROMESA_CAMPANA_bEsPrueba DEFAULT 0
    );
    CREATE INDEX IX_TT_PROMESA_CAMPANA_vDocumento ON dbo.TT_PROMESA_CAMPANA (vDocumento);
    CREATE INDEX IX_TT_PROMESA_CAMPANA_vCallId ON dbo.TT_PROMESA_CAMPANA (vCallId);
END;
GO

-- Validación de identidad por llamada del perfil validador (reemplaza a CNTSEC.dbo.AGENTEIATT01).
IF OBJECT_ID('dbo.TT_VALIDACION_LLAMADA') IS NULL
BEGIN
    CREATE TABLE dbo.TT_VALIDACION_LLAMADA (
        iId              BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_TT_VALIDACION_LLAMADA PRIMARY KEY,
        vCallId          NVARCHAR(64)   NOT NULL CONSTRAINT UQ_TT_VALIDACION_LLAMADA_vCallId UNIQUE,  -- uuid de la llamada en el discador
        vDocumento       NVARCHAR(20)   NOT NULL,  -- documento del cliente llamado
        vTelefono        NVARCHAR(20)   NOT NULL,  -- teléfono marcado
        dInicio          DATETIME2      NOT NULL,  -- fecha y hora en que contestó
        dFin             DATETIME2      NULL,      -- fecha y hora en que colgó
        iDuracionSeg     INT            NULL,      -- segundos desde que contestó hasta que colgó
        bEsCliente       BIT            NOT NULL,  -- 1 = identidad validada
        vResultado       NVARCHAR(30)   NOT NULL,  -- CONTACTO_VALIDADO | SIN_VALIDAR | TERCERO | NUMERO_EQUIVOCADO | NO_EXISTE
        vResumen         NVARCHAR(2000) NULL,      -- resumen generado por el agente
        dRegistro        DATETIME2      NOT NULL CONSTRAINT DF_TT_VALIDACION_LLAMADA_dRegistro DEFAULT GETDATE()
    );
    CREATE INDEX IX_TT_VALIDACION_LLAMADA_vDocumento ON dbo.TT_VALIDACION_LLAMADA (vDocumento, dInicio);
END;
GO

/* -------------------------------------------------------------------------------------------------
   Verificación: deben listarse 13 tablas.
   ------------------------------------------------------------------------------------------------- */
SELECT TABLE_NAME
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_SCHEMA = 'dbo' AND (TABLE_NAME LIKE 'TM[_]%' OR TABLE_NAME LIKE 'TT[_]%')
ORDER BY TABLE_NAME;
GO
