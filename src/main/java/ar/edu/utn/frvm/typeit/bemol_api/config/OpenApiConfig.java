package ar.edu.utn.frvm.typeit.bemol_api.config;

import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import com.fasterxml.jackson.databind.JavaType;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.media.Schema;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.Iterator;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
  private static final String APPLICATION_PACKAGE_PREFIX = "ar.edu.utn.frvm.typeit.bemol_api.";
  private static final String DOCUMENTED_VERSION_PREFIX = "/api/" + Version.V1;
  private static final String PUBLIC_VERSION_PREFIX = "/api/v" + Version.V1;

  @Bean
  OpenApiCustomizer publicApiVersionPaths() {
    return OpenApiConfig::usePublicVersionPaths;
  }

  @Bean
  ModelConverter jspecifyRecordSchemaConverter() {
    return OpenApiConfig::applyJSpecifyNullability;
  }

  private static void usePublicVersionPaths(final OpenAPI openApi) {
    if (openApi.getPaths() == null) {
      return;
    }

    final Paths publicPaths = new Paths();
    openApi
        .getPaths()
        .forEach((path, pathItem) -> publicPaths.addPathItem(toPublicVersionPath(path), pathItem));
    openApi.setPaths(publicPaths);
  }

  private static String toPublicVersionPath(final String path) {
    if (path.equals(DOCUMENTED_VERSION_PREFIX)
        || path.startsWith(DOCUMENTED_VERSION_PREFIX + "/")) {
      return PUBLIC_VERSION_PREFIX + path.substring(DOCUMENTED_VERSION_PREFIX.length());
    }
    return path;
  }

  @SuppressWarnings("rawtypes")
  private static @Nullable Schema<?> applyJSpecifyNullability(
      final AnnotatedType type,
      final ModelConverterContext context,
      final Iterator<ModelConverter> chain) {
    if (!chain.hasNext()) {
      return null;
    }

    final Schema<?> schema = chain.next().resolve(type, context, chain);
    final Class<?> rawClass = resolveRawClass(type.getType());
    if (schema == null
        || rawClass == null
        || !rawClass.isRecord()
        || !rawClass.getName().startsWith(APPLICATION_PACKAGE_PREFIX)
        || !isNullMarked(rawClass)) {
      return schema;
    }

    final Map<String, Schema> properties = schema.getProperties();
    if (properties == null || properties.isEmpty()) {
      return schema;
    }

    for (final RecordComponent component : rawClass.getRecordComponents()) {
      final String fieldName = component.getName();
      final Schema propertySchema = properties.get(fieldName);
      if (propertySchema == null) {
        continue;
      }

      if (schema.getRequired() == null || !schema.getRequired().contains(fieldName)) {
        schema.addRequiredItem(fieldName);
      }

      if (isNullableComponent(component)) {
        propertySchema.setNullable(true);
      }
    }

    return schema;
  }

  private static @Nullable Class<?> resolveRawClass(final @Nullable Type type) {
    if (type instanceof JavaType javaType) {
      return javaType.getRawClass();
    }
    if (type instanceof Class<?> clazz) {
      return clazz;
    }
    return null;
  }

  private static boolean isNullMarked(final Class<?> clazz) {
    if (clazz.isAnnotationPresent(NullMarked.class)) {
      return true;
    }
    final Package pkg = clazz.getPackage();
    return pkg != null && pkg.isAnnotationPresent(NullMarked.class);
  }

  private static boolean isNullableComponent(final RecordComponent component) {
    return component.isAnnotationPresent(Nullable.class)
        || component.getAnnotatedType().isAnnotationPresent(Nullable.class);
  }
}
