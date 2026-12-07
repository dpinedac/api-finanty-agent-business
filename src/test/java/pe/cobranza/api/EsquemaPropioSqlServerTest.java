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
 * specs/sql/esquema_propio.sql y specs/sql/config_agente.sql son la única forma de crear las tablas propias en
 * SQL Server (esquema agenteia de CNTSEC, ddl-auto: none). Esta prueba los ejecuta en H2 en modo de compatibilidad
 * SQL Server y luego hace que Hibernate,
 * con el dialecto de SQL Server, valide el esquema contra las entidades JPA (lo mismo que ddl-auto: validate).
 * Además compara columna a columna cada tabla del script con su entidad, para que no falte ni sobre ninguna.
 *
 * Diferencia de sintaxis que se salta de forma explícita y acotada (documentada en la cabecera del script):
 * las guardas de idempotencia T-SQL (`IF OBJECT_ID(...) IS NULL`, `BEGIN`, `END;`) y la creación del esquema
 * (`IF SCHEMA_ID(...)` + `EXEC('CREATE SCHEMA ...')`), que H2 no entiende; el esquema lo crea la prueba.
 * Todo lo demás se ejecuta tal cual.
 */
class EsquemaPropioSqlServerTest {

    private static final Path SCRIPT = Path.of("specs/sql/esquema_propio.sql");
    private static final Path SCRIPT_CONFIG = Path.of("specs/sql/config_agente.sql");
    private static final String ESQUEMA = "agenteia";
    private static final String PAQUETE_CONFIG = "pe.cobranza.api.configuracionagente";

    /** H2 en modo SQL Server; los scripts usan el esquema agenteia, que se crea antes de ejecutarlos. */
    private static final String URL = "jdbc:h2:mem:esquema_propio;MODE=MSSQLServer;DB_CLOSE_DELAY=-1";
    private static final String URL_ESQUEMA = URL + ";SCHEMA=" + ESQUEMA;

    private static final Pattern GUARDA = Pattern.compile(
            "^(IF OBJECT_ID\\(.*\\) IS NULL|IF SCHEMA_ID\\(.*\\) IS NULL|EXEC\\('CREATE SCHEMA .*'\\);?|BEGIN|END;?)$",
            Pattern.CASE_INSENSITIVE);

    @Test
    @DisplayName("esquema_propio.sql + config_agente.sql crean en H2 (MODE=MSSQLServer) un esquema que Hibernate valida contra las entidades, columna a columna")
    void hibernateValidaElEsquemaCreadoPorElScript() throws Exception {
        try (Connection con = DriverManager.getConnection(URL, "sa", "")) {
            try (var st = con.createStatement()) {
                st.execute("CREATE SCHEMA IF NOT EXISTS " + ESQUEMA);
                st.execute("SET SCHEMA " + ESQUEMA);
            }
            List<String> sentencias = new ArrayList<>(sentenciasEjecutables(SCRIPT));
            sentencias.addAll(sentenciasEjecutables(SCRIPT_CONFIG));
            for (String sentencia : sentencias) {
                try (var st = con.createStatement()) {
                    st.execute(sentencia);
                } catch (SQLException e) {
                    throw new AssertionError("H2 (MODE=MSSQLServer) rechazó una sentencia de los scripts"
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
                    // Las mismas estrategias de nombres que aplica Spring Boot (callId -> call_id).
                    .applySetting(AvailableSettings.PHYSICAL_NAMING_STRATEGY,
                            "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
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

                Map<String, Set<String>> enScript = new TreeMap<>(columnasDelScript(SCRIPT));
                enScript.putAll(columnasDelScript(SCRIPT_CONFIG));

                assertThat(enScript.keySet()).as("tablas del script vs. entidades").isEqualTo(enEntidades.keySet());
                enScript.forEach((tabla, columnas) ->
                        assertThat(columnas).as("columnas de " + tabla).isEqualTo(enEntidades.get(tabla)));
            } finally {
                StandardServiceRegistryBuilder.destroy(registro);
            }
        }
    }

    @Test
    @DisplayName("esquema_propio.sql cubre las ocho tablas del núcleo y config_agente.sql las cuatro del depósito de configuración, todas en agenteia")
    void scriptsCubrenTodasLasTablasEnAgenteia() throws IOException {
        assertThat(columnasDelScript(SCRIPT).keySet()).containsExactly("cliente", "deuda", "evento_llamada", "llamada",
                "promesa_campana", "promesa_pago", "rellamada", "resultado_llamada");
        assertThat(columnasDelScript(SCRIPT_CONFIG).keySet()).containsExactly("config_agente_borrador",
                "config_agente_borrador_archivo", "config_agente_version", "config_agente_version_archivo");
        for (Path script : List.of(SCRIPT, SCRIPT_CONFIG)) {
            String texto = Files.readString(script, StandardCharsets.UTF_8);
            assertThat(texto).as(script + " sin tablas en dbo").doesNotContain("dbo.");
            assertThat(texto).as(script + " crea el esquema").contains("IF SCHEMA_ID('agenteia') IS NULL");
        }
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
        assertThat(clases).hasSize(10);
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

    /** Quita comentarios y las guardas T-SQL de idempotencia; devuelve las sentencias separadas por ';'. */
    private static List<String> sentenciasEjecutables(Path script) throws IOException {
        var sb = new StringBuilder();
        for (String linea : Files.readAllLines(script, StandardCharsets.UTF_8)) {
            String sinComentario = linea.contains("--") ? linea.substring(0, linea.indexOf("--")) : linea;
            String limpia = sinComentario.strip();
            if (limpia.isEmpty() || GUARDA.matcher(limpia).matches()) continue;
            sb.append(sinComentario).append('\n');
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
        for (String linea : Files.readAllLines(script, StandardCharsets.UTF_8)) {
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
