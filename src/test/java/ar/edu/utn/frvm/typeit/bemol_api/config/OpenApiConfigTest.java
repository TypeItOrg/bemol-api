package ar.edu.utn.frvm.typeit.bemol_api.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class OpenApiConfigTest {
  record SampleNullMarkedResponse(UUID id, @Nullable String notes) {}

  @Test
  void marksJSpecifyRecordFieldsRequiredAndNullableAutomatically() {
    final ModelConverters converters = new ModelConverters();
    converters.addConverter(new OpenApiConfig().jspecifyRecordSchemaConverter());

    final var resolved =
        converters.resolveAsResolvedSchema(new AnnotatedType(SampleNullMarkedResponse.class));
    final Schema<?> schema = resolved.schema;

    assertThat(schema).isNotNull();
    assertThat(schema.getRequired()).containsExactlyInAnyOrder("id", "notes");
    final var properties = java.util.Objects.requireNonNull(schema.getProperties());
    assertThat(java.util.Objects.requireNonNull(properties.get("id")).getNullable())
        .isNotEqualTo(Boolean.TRUE);
    assertThat(java.util.Objects.requireNonNull(properties.get("notes")).getNullable()).isTrue();
  }

  @Test
  void usesThePublicVersionPrefixInDocumentedPaths() {
    final PathItem institutions = new PathItem();
    final PathItem health = new PathItem();
    final PathItem otherVersion = new PathItem();
    final PathItem root = new PathItem();
    final OpenAPI openApi =
        new OpenAPI()
            .paths(
                new Paths()
                    .addPathItem("/api/1/institutions", institutions)
                    .addPathItem("/api/1", root)
                    .addPathItem("/api/10/institutions", otherVersion)
                    .addPathItem("/actuator/health", health));

    new OpenApiConfig().publicApiVersionPaths().customise(openApi);

    assertThat(openApi.getPaths())
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                "/api/v1/institutions",
                institutions,
                "/api/v1",
                root,
                "/api/10/institutions",
                otherVersion,
                "/actuator/health",
                health));
  }

  @Test
  void toleratesADocumentWithoutPaths() {
    final OpenAPI openApi = new OpenAPI();

    new OpenApiConfig().publicApiVersionPaths().customise(openApi);

    assertThat(openApi.getPaths()).isNull();
  }
}
