package pe.cobranza.api;

import jakarta.persistence.Entity;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.dialect.SQLServerDialect;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * specs/sql/fntagent/01_crear_tablas_fntagent.sql es la única forma de crear las tablas propias en SQL Server
 * (BD FNTAgent, esquema dbo, ddl-auto: none; lo ejecuta la DBA). Esta prueba lo ejecuta en H2 en modo de
 * compatibilidad SQL Server y luego hace que Hibernate,
 * con el dialecto de SQL Server, valide el esquema contra las entidades JPA (lo mismo que ddl-auto: validate).
 * Además compara columna a columna cada tabla del script con su entidad, para que no falte ni sobre ninguna.
 *
 * Diferencias de sintaxis que se saltan de forma explícita y acotada: las guardas de idempotencia T-SQL
 * (`IF OBJECT_ID(...) IS NULL`, `BEGIN`, `END;`), `USE FNTAgent;` y los separadores de lote `GO`, que H2 no
 * entiende, y el nombre de las restricciones DEFAULT (`CONSTRAINT DF_x DEFAULT v` pasa a `DEFAULT v`); el esquema
 * dbo lo crea la prueba. Todo lo demás se ejecuta tal cual.
 */
class EsquemaPropioSqlServerTest {

    private static final Path SCRIPT = Path.of("specs/sql/fntagent/01_crear_tablas_fntagent.sql");
    private static final String ESQUEMA = "dbo";
    private static final String PAQUETE_CONFIG = "pe.cobranza.api.configuracionagente";

    /** H2 en modo SQL Server; el script usa el esquema dbo, que se crea antes de ejecutarlo. */
    private static final String URL = "jdbc:h2:mem:esquema_propio;MODE=MSSQLServer;DB_CLOSE_DELAY=-1";
    private static final String URL_ESQUEMA = URL + ";SCHEMA=" + ESQUEMA;

    private static final Pattern GUARDA = Pattern.compile(
            "^(IF OBJECT_ID\\(.*\\) IS NULL|USE FNTAgent;?|GO|BEGIN|END;?)$",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern DEFAULT_CON_NOMBRE = Pattern.compile("CONSTRAINT\\s+DF_\\w+\\s+DEFAULT");

    @Test
    @DisplayName("01_crear_tablas_fntagent.sql crea en H2 (MODE=MSSQLServer) un esquema que Hibernate valida contra las entidades, columna a columna")
    void hibernateValidaElEsquemaCreadoPorElScript() throws Exception {
        try (Connection con = DriverManager.getConnection(URL, "sa", "")) {
            try (var st = con.createStatement()) {
                st.execute("CREATE SCHEMA IF NOT EXISTS " + ESQUEMA);
                st.execute("SET SCHEMA " + ESQUEMA);
            }
            List<String> sentencias = sentenciasEjecutables(SCRIPT);
            for (String sentencia : sentencias) {
                try (var st = con.createStatement()) {
                    st.execute(sentencia);
                } catch (SQLException e) {
                    throw new AssertionError("H2 (MODE=MSSQLServer) rechazó una sentencia del script"
                            + ":\n" + sentencia + "\n" + e.getMessage(), e);
                }
            }

            StandardServiceRegistry registro = new StandardServiceRegistryBuilder()
                    .applySetting(AvailableSettings.URL, URL_ESQUEMA)
                    // Igual que spring.jpa.properties.hibernate.default_schema en application.yml.
                    .applySetting(AvailableSettings.DEFAULT_SCHEMA, ESQUEMA)
                    .applySetting(AvailableSettings.USER, "sa")
                    .applySetting(AvailableSettings.PASS, "")
                    // Instancia, no nombre de clase: así Hibernate no consulta sys.databases (que H2 no tiene).
                    .applySetting(AvailableSettings.DIALECT, new SqlServerSobreH2())
                    // H2 reporta sus tablas como "BASE TABLE"; el dialecto de SQL Server solo busca TABLE y VIEW.
                    .applySetting(AvailableSettings.EXTRA_PHYSICAL_TABLE_TYPES, "BASE TABLE")
                    // Equivalente a spring.jpa.hibernate.ddl-auto=validate: tablas, columnas y tipos compatibles.
                    .applySetting(AvailableSettings.HBM2DDL_AUTO, "validate")
                    // La misma estrategia física de application.yml: nombres tal cual en @Table/@Column (vDocumento).
                    .applySetting(AvailableSettings.PHYSICAL_NAMING_STRATEGY,
                            "org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl")
                    .applySetting(AvailableSettings.IMPLICIT_NAMING_STRATEGY,
                            "org.springframework.boot.hibernate.SpringImplicitNamingStrategy")
                    .build();
            try {
                var fuentes = new MetadataSources(registro);
                entidades().forEach(fuentes::addAnnotatedClass);
                Metadata metadata = fuentes.buildMetadata();
                // Ni falta ni sobra ninguna columna: el script debe ser exactamente lo que mapean las entidades.
                // Se leen antes de construir la SessionFactory, que al cerrarse destruye el registro.
                Map<String, Set<String>> enEntidades = columnasDe(metadata);

                // Construir la SessionFactory ejecuta la validación; falla con SchemaManagementException si algo no cuadra.
                metadata.buildSessionFactory().close();

                Map<String, Set<String>> enScript = columnasDelScript(SCRIPT);

                assertThat(enScript.keySet()).as("tablas del script vs. entidades").isEqualTo(enEntidades.keySet());
                enScript.forEach((tabla, columnas) ->
                        assertThat(columnas).as("columnas de " + tabla).isEqualTo(enEntidades.get(tabla)));
            } finally {
                StandardServiceRegistryBuilder.destroy(registro);
            }
        }
    }

    @Test
    @DisplayName("El script crea las 13 tablas TM_/TT_ en dbo de FNTAgent, con columnas prefijadas por tipo de dato")
    void scriptCubreTodasLasTablasConLaNomenclatura() throws IOException {
        Map<String, Set<String>> tablas = columnasDelScript(SCRIPT);
        assertThat(tablas.keySet()).containsExactly("tm_cliente", "tm_config_agente_borrador",
                "tm_config_agente_borrador_archivo", "tm_config_agente_version", "tm_config_agente_version_archivo",
                "tm_deuda", "tt_evento_llamada", "tt_llamada", "tt_promesa_campana", "tt_promesa_pago",
                "tt_rellamada", "tt_resultado_llamada", "tt_validacion_llamada");
        // Prefijo de cada columna: i (int/bigint), v (varchar/nvarchar), d (date/datetime), n (numeric), b (bit).
        tablas.forEach((tabla, columnas) -> columnas.forEach(c ->
                assertThat(c).as("prefijo de " + tabla + "." + c).matches("[ivdnb][a-z0-9]+")));
        String texto = Files.readString(SCRIPT, StandardCharsets.UTF_8);
        assertThat(texto).as("se ejecuta en la base FNTAgent").contains("USE FNTAgent;");
    }

    // ---------- utilidades ----------

    /** Todas las entidades JPA, descubiertas por anotación: una entidad nueva sin tabla hace fallar la prueba. */
    private static List<Class<?>> entidades() throws ClassNotFoundException {
        var escaner = new ClassPathScanningCandidateComponentProvider(false);
        escaner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
        List<Class<?>> clases = new ArrayList<>();
        for (var bd : escaner.findCandidateComponents("pe.cobranza.api")) {
            clases.add(Class.forName(bd.getBeanClassName()));
        }
        assertThat(clases).hasSize(11);
        assertThat(clases).filteredOn(c -> c.getName().startsWith(PAQUETE_CONFIG + ".")).hasSize(2);
        return clases;
    }

    /**
     * Dialecto de SQL Server para validar sobre H2. H2 (MODE=MSSQLServer) guarda NVARCHAR y NVARCHAR(MAX) como
     * VARCHAR sin distinguir texto nacional ni largo, así que reporta VARCHAR donde SQL Server real reporta NVARCHAR
     * (y Hibernate espera NCLOB para un @Lob @Nationalized). Solo por esa limitación de H2 se tratan como
     * equivalentes entre sí los tipos de texto (CHAR, VARCHAR, CLOB y sus variantes nacionales); el resto de la
     * comparación de tipos es la del dialecto. Contra SQL Server real, `ddl-auto=validate` pasa sin esta
     * concesión (comprobado en FNTSRVD4).
     */
    private static final class SqlServerSobreH2 extends SQLServerDialect {
        private static final Set<Integer> TEXTO = Set.of(java.sql.Types.CHAR, java.sql.Types.VARCHAR,
                java.sql.Types.LONGVARCHAR, java.sql.Types.CLOB, java.sql.Types.NCHAR, java.sql.Types.NVARCHAR,
                java.sql.Types.LONGNVARCHAR, java.sql.Types.NCLOB);

        @Override
        public boolean equivalentTypes(int tipo1, int tipo2) {
            return super.equivalentTypes(tipo1, tipo2) || (TEXTO.contains(tipo1) && TEXTO.contains(tipo2));
        }
    }

    /** tabla -> columnas que mapean las entidades de {@code metadata}. */
    private static Map<String, Set<String>> columnasDe(Metadata metadata) {
        Map<String, Set<String>> resultado = new TreeMap<>();
        for (var espacio : metadata.getDatabase().getNamespaces()) {
            for (var tabla : espacio.getTables()) {
                Set<String> columnas = new TreeSet<>();
                tabla.getColumns().forEach(c -> columnas.add(c.getName().toLowerCase()));
                resultado.put(tabla.getName().toLowerCase(), columnas);
            }
        }
        return resultado;
    }

    /** Líneas del script sin los comentarios de bloque (barra-asterisco ... asterisco-barra). */
    private static List<String> lineas(Path script) throws IOException {
        String texto = Files.readString(script, StandardCharsets.UTF_8).replaceAll("(?s)/\\*.*?\\*/", "");
        return texto.lines().toList();
    }

    /** Quita comentarios, `USE`, `GO` y las guardas T-SQL de idempotencia; devuelve las sentencias separadas por ';'. */
    private static List<String> sentenciasEjecutables(Path script) throws IOException {
        var sb = new StringBuilder();
        for (String linea : lineas(script)) {
            String sinComentario = linea.contains("--") ? linea.substring(0, linea.indexOf("--")) : linea;
            String limpia = sinComentario.strip();
            if (limpia.isEmpty() || GUARDA.matcher(limpia).matches()) continue;
            // H2 no admite el nombre de una restricción DEFAULT (`CONSTRAINT DF_x DEFAULT v`): se quita solo el nombre.
            sb.append(DEFAULT_CON_NOMBRE.matcher(sinComentario).replaceAll("DEFAULT")).append('\n');
        }
        List<String> sentencias = new ArrayList<>();
        for (String s : sb.toString().split(";")) {
            if (!s.isBlank()) sentencias.add(s.strip());
        }
        return sentencias;
    }

    /** tabla -> columnas declaradas en cada CREATE TABLE del script (primer token de cada línea que no sea CONSTRAINT). */
    private static Map<String, Set<String>> columnasDelScript(Path script) throws IOException {
        Map<String, Set<String>> resultado = new TreeMap<>();
        String tablaActual = null;
        for (String linea : lineas(script)) {
            String limpia = (linea.contains("--") ? linea.substring(0, linea.indexOf("--")) : linea).strip();
            if (limpia.isEmpty()) continue;
            if (limpia.toUpperCase().startsWith("CREATE TABLE ")) {
                tablaActual = limpia.substring("CREATE TABLE ".length()).replace("(", " ").split("\\s+")[0]
                        .replace(ESQUEMA + ".", "").toLowerCase();
                resultado.put(tablaActual, new TreeSet<>());
                continue;
            }
            if (tablaActual == null) continue;
            if (limpia.startsWith(")")) { tablaActual = null; continue; }
            String token = limpia.split("\\s+")[0];
            if (token.equalsIgnoreCase("CONSTRAINT") || token.equalsIgnoreCase("REFERENCES")) continue;
            resultado.get(tablaActual).add(token.toLowerCase());
        }
        return resultado;
    }
}
