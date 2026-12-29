package ar.edu.utn.frvm.typeit.bemol_api.support;

import org.jspecify.annotations.Nullable;

/**
 * Clones the shared pre-migrated PostgreSQL 18 database so each isolated suite starts in ~20 ms.
 */
public final class PostgresTestDatabase {

  private final String databaseName;
  private @Nullable String jdbcUrl;

  public PostgresTestDatabase(final String image, final String databaseName) {
    if (!databaseName.matches("[a-z][a-z0-9_]{0,62}")) {
      throw new IllegalArgumentException("Use a simple PostgreSQL test database identifier");
    }
    this.databaseName = databaseName;
  }

  public synchronized String getJdbcUrl() {
    if (jdbcUrl == null) {
      jdbcUrl = SharedTestContainers.cloneMigratedDatabase(databaseName);
    }

    return jdbcUrl;
  }

  public String getUsername() {
    return SharedTestContainers.postgresUsername();
  }

  public String getPassword() {
    return SharedTestContainers.postgresPassword();
  }
}
