package ar.edu.utn.frvm.typeit.bemol_api.support;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.DockerImageName;

/** Owns the single shared PostgreSQL 18 and Redis 7 containers for the test JVM. */
public final class SharedTestContainers {

  private static final String TEMPLATE_DEV_DB = "bemol_template_dev";

  // Ryuk stops these containers when the test JVM exits; Spring contexts may outlive a test class.
  @SuppressWarnings("resource")
  private static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>(DockerImageName.parse("postgres:18-alpine"))
          .withDatabaseName("bemol_test")
          .withUsername("test")
          .withPassword("test")
          .withTmpFs(Map.of("/var/lib/postgresql", "rw"))
          .withCommand(
              "postgres",
              "-c",
              "fsync=off",
              "-c",
              "synchronous_commit=off",
              "-c",
              "full_page_writes=off",
              "-c",
              "max_connections=100");

  @SuppressWarnings("resource")
  private static final GenericContainer<?> REDIS =
      new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

  private static volatile boolean started;
  private static volatile boolean devTemplateReady;
  private static volatile @org.jspecify.annotations.Nullable String primaryDatabaseUrl;

  private SharedTestContainers() {}

  public static void ensureStarted() {
    if (!started) {
      synchronized (SharedTestContainers.class) {
        if (!started) {
          Startables.deepStart(POSTGRES, REDIS).join();
          started = true;
        }
      }
    }
  }

  public static String postgresJdbcUrl() {
    ensureStarted();
    return POSTGRES.getJdbcUrl();
  }

  /** Returns a pre-migrated primary database cloned from the shared Flyway template. */
  public static synchronized String primaryDatabaseJdbcUrl() {
    if (primaryDatabaseUrl == null) {
      primaryDatabaseUrl = cloneMigratedDatabase("bemol_primary");
    }
    return primaryDatabaseUrl;
  }

  public static String postgresUsername() {
    return "test";
  }

  public static String postgresPassword() {
    return "test";
  }

  public static String redisHost() {
    ensureStarted();
    return REDIS.getHost();
  }

  public static int redisPort() {
    ensureStarted();
    return REDIS.getMappedPort(6379);
  }

  /**
   * Clones the once-migrated PostgreSQL template database in ~20 ms instead of re-running Flyway.
   */
  public static synchronized String cloneMigratedDatabase(final String databaseName) {
    if (!databaseName.matches("[a-z][a-z0-9_]{0,62}")) {
      throw new IllegalArgumentException("Use a simple PostgreSQL test database identifier");
    }
    ensureDevTemplateReady();
    executeAdminSql("CREATE DATABASE " + databaseName + " WITH TEMPLATE " + TEMPLATE_DEV_DB);
    return jdbcUrlFor(databaseName);
  }

  private static void ensureDevTemplateReady() {
    ensureStarted();
    if (devTemplateReady) {
      return;
    }
    executeAdminSql("CREATE DATABASE " + TEMPLATE_DEV_DB);
    Flyway.configure()
        .dataSource(jdbcUrlFor(TEMPLATE_DEV_DB), postgresUsername(), postgresPassword())
        .locations("classpath:db/migration", "classpath:db/dev")
        .sqlMigrationPrefix("")
        .outOfOrder(true)
        .load()
        .migrate();
    terminateConnections(TEMPLATE_DEV_DB);
    devTemplateReady = true;
  }

  private static void executeAdminSql(final String sql) {
    try (final var connection =
            DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), postgresUsername(), postgresPassword());
        final var statement = connection.createStatement()) {
      statement.execute(sql);
    } catch (final SQLException exception) {
      throw new IllegalStateException("PostgreSQL admin command failed: " + sql, exception);
    }
  }

  private static void terminateConnections(final String databaseName) {
    try (final var connection =
            DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), postgresUsername(), postgresPassword());
        final var statement =
            connection.prepareStatement(
                "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = ? AND pid <> pg_backend_pid()")) {
      statement.setString(1, databaseName);
      statement.execute();
    } catch (final SQLException exception) {
      throw new IllegalStateException(
          "Could not close template connections for " + databaseName, exception);
    }
  }

  private static String jdbcUrlFor(final String databaseName) {
    return POSTGRES.getJdbcUrl().replace("/" + POSTGRES.getDatabaseName(), "/" + databaseName);
  }
}
