package ar.edu.utn.frvm.typeit.bemol_api.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresAnyPermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresPlatformRole;
import ar.edu.utn.frvm.typeit.bemol_api.common.exceptions.ApplicationException;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.UnversionedRestController;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.core.type.filter.RegexPatternTypeFilter;
import org.springframework.data.repository.Repository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Enforces structural, security-boundary, versioning, payload, exception, and profile contracts.
 */
class ArchitectureConventionTest {
  private static final String BASE_PACKAGE = "ar.edu.utn.frvm.typeit.bemol_api";
  private static final Pattern FLYWAY_FILENAME =
      Pattern.compile("^\\d{14}__[a-z][a-z0-9_]*\\.sql$");

  private static final Set<String> NON_RECORD_PAYLOAD_ALLOWLIST = Set.of();
  private static final Set<String> NON_APPLICATION_EXCEPTION_ALLOWLIST =
      Set.of("MailSendingException");
  private static final Set<String> NON_TRANSACTIONAL_USE_CASE_ALLOWLIST =
      Set.of(
          "AuditFilterOptionsUseCase",
          "GetActiveSessionsUseCase",
          "GetCurrentPlatformAccountUseCase",
          "GetInstitutionUseCase",
          "GetPersonUseCase",
          "IsPlatformSessionActiveUseCase",
          "IsSessionActiveUseCase",
          "ListCountriesUseCase",
          "ListInstitutionsUseCase",
          "ListSystemRolesUseCase",
          "PasswordLoginWithAttemptUseCase",
          "ReAuthenticateUseCase",
          "ResolveInstitutionPublicAccessUseCase");

  private static final Set<String> NON_TRANSACTIONAL_USE_CASE_METHOD_ALLOWLIST =
      Set.of("InstitutionLogoUseCase.presignLogoUrl");

  private static final Set<String> NON_PERMISSION_CONTROLLER_ALLOWLIST =
      Set.of(
          "AccountEmailConfirmationController",
          "AuthController",
          "CityController",
          "CountryController",
          "EmailVerificationController",
          "GreetingController",
          "GuardianDependentController",
          "InstitutionalSearchController",
          "OperatingProfileController",
          "OwnAccessActivationController",
          "OwnCourseEnrollmentGradeController",
          "PasskeyController",
          "PlatformAccountSelfServiceController",
          "PlatformAuthController",
          "PlatformPasskeyController",
          "ProvinceController",
          "SelfServiceCourseEnrollmentController",
          "SelfServiceEnrollmentApplicationController",
          "SelfServiceEnrollmentAttachmentController",
          "TeacherCourseController",
          "TeacherCourseGradeController");

  private static final Set<String> NON_PERMISSION_METHOD_ALLOWLIST =
      Set.of(
          "CourseEnrollmentController.listMine",
          "CourseEnrollmentController.ownWeeklySchedules",
          "InstitutionController.get",
          "InstitutionController.list",
          "InstitutionController.logo",
          "InstitutionController.resolve",
          "PersonController.me",
          "PersonController.updateMe");

  @Test
  void placesAllSpringDataRepositoriesUnderInterfacesPackages() {
    final var scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AssignableTypeFilter(Repository.class));
    final List<String> violations = new ArrayList<>();

    for (final var bean : scanner.findCandidateComponents(BASE_PACKAGE)) {
      final String name = Objects.requireNonNull(bean.getBeanClassName());
      if (!name.contains(".interfaces.")) {
        violations.add(name + ": repository must reside under an 'interfaces' package");
      }
    }
    assertThat(violations).isEmpty();
  }

  @Test
  void requiresJavaRecordsForRequestAndResponsePayloads() {
    final var scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(
        new RegexPatternTypeFilter(Pattern.compile(".*\\.payloads\\..*(Request|Response)$")));
    final List<String> violations = new ArrayList<>();
    final Set<String> seenAllowed = new TreeSet<>();

    for (final var bean : scanner.findCandidateComponents(BASE_PACKAGE)) {
      final Class<?> type = resolveClass(bean.getBeanClassName());
      if (type.isRecord()) {
        continue;
      }
      if (NON_RECORD_PAYLOAD_ALLOWLIST.contains(type.getSimpleName())) {
        seenAllowed.add(type.getSimpleName());
      } else {
        violations.add(type.getName() + ": payload must be a Java record");
      }
    }

    for (final String allowed : NON_RECORD_PAYLOAD_ALLOWLIST) {
      if (!seenAllowed.contains(allowed)) {
        violations.add("Stale NON_RECORD_PAYLOAD_ALLOWLIST entry: " + allowed);
      }
    }
    assertThat(violations).isEmpty();
  }

  @Test
  void requiresCustomExceptionsToExtendApplicationException() {
    final var scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(".*Exception$")));
    final List<String> violations = new ArrayList<>();
    final Set<String> seenAllowed = new TreeSet<>();

    for (final var bean : scanner.findCandidateComponents(BASE_PACKAGE)) {
      final Class<?> type = resolveClass(bean.getBeanClassName());
      if (!Throwable.class.isAssignableFrom(type) || type == ApplicationException.class) {
        continue;
      }
      if (ApplicationException.class.isAssignableFrom(type)) {
        continue;
      }
      if (NON_APPLICATION_EXCEPTION_ALLOWLIST.contains(type.getSimpleName())) {
        seenAllowed.add(type.getSimpleName());
      } else {
        violations.add(type.getName() + ": custom exception must extend ApplicationException");
      }
    }

    for (final String allowed : NON_APPLICATION_EXCEPTION_ALLOWLIST) {
      if (!seenAllowed.contains(allowed)) {
        violations.add("Stale NON_APPLICATION_EXCEPTION_ALLOWLIST entry: " + allowed);
      }
    }
    assertThat(violations).isEmpty();
  }

  @Test
  void enforcesControllerVersioningAndExplicitSecurityBoundaries() {
    final var scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
    final List<String> violations = new ArrayList<>();
    final Set<String> seenUnprotectedControllers = new TreeSet<>();
    final Set<String> seenUnprotectedMethods = new TreeSet<>();

    for (final var bean : scanner.findCandidateComponents(BASE_PACKAGE)) {
      final Class<?> controller = resolveClass(bean.getBeanClassName());
      final boolean unversioned =
          AnnotatedElementUtils.hasAnnotation(controller, UnversionedRestController.class);
      final boolean classSecured = hasSecurityAnnotation(controller);
      final RequestMapping classMapping =
          AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);

      for (final Method method : controller.getDeclaredMethods()) {
        if (!Modifier.isPublic(method.getModifiers())) {
          continue;
        }
        final RequestMapping mapping =
            AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
        if (mapping == null) {
          continue;
        }

        final String endpointId = controller.getSimpleName() + "." + method.getName();
        final String effectiveVersion =
            !mapping.version().isEmpty()
                ? mapping.version()
                : (classMapping != null ? classMapping.version() : "");
        if (!unversioned && !Version.V1.equals(effectiveVersion)) {
          violations.add(
              endpointId + ": versioned @RestController handler must declare version = Version.V1");
        }

        if (!classSecured && !hasSecurityAnnotation(method)) {
          if (NON_PERMISSION_CONTROLLER_ALLOWLIST.contains(controller.getSimpleName())) {
            seenUnprotectedControllers.add(controller.getSimpleName());
          } else if (NON_PERMISSION_METHOD_ALLOWLIST.contains(endpointId)) {
            seenUnprotectedMethods.add(endpointId);
          } else {
            violations.add(
                endpointId
                    + ": endpoint lacks @RequiresPermission/@RequiresAnyPermission/@RequiresPlatformRole (add security annotation or justify in allowlist)");
          }
        }
      }
    }

    assertThat(violations).isEmpty();
  }

  @Test
  void enforcesUseCaseTransactionBoundariesAndReadOnlyReads() {
    final var scanner = new ClassPathScanningCandidateComponentProvider(false);
    scanner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(".*UseCase$")));
    final List<String> violations = new ArrayList<>();

    for (final var bean : scanner.findCandidateComponents(BASE_PACKAGE)) {
      final Class<?> useCase = resolveClass(bean.getBeanClassName());
      if (useCase.isInterface() || Modifier.isAbstract(useCase.getModifiers())) {
        continue;
      }

      final Transactional classTx =
          AnnotatedElementUtils.findMergedAnnotation(useCase, Transactional.class);
      final boolean isReadUseCase =
          useCase.getSimpleName().startsWith("Get") || useCase.getSimpleName().startsWith("List");

      for (final Method method : useCase.getDeclaredMethods()) {
        if (!Modifier.isPublic(method.getModifiers())
            || Modifier.isStatic(method.getModifiers())
            || method.isAnnotationPresent(Autowired.class)
            || method.isSynthetic()
            || method.isBridge()) {
          continue;
        }
        final Transactional methodTx =
            AnnotatedElementUtils.findMergedAnnotation(method, Transactional.class);
        final Transactional effectiveTx = methodTx != null ? methodTx : classTx;
        final String methodId = useCase.getSimpleName() + "." + method.getName();

        if (effectiveTx == null) {
          if (!NON_TRANSACTIONAL_USE_CASE_ALLOWLIST.contains(useCase.getSimpleName())
              && !NON_TRANSACTIONAL_USE_CASE_METHOD_ALLOWLIST.contains(methodId)) {
            violations.add(methodId + ": public *UseCase method must declare @Transactional");
          }
        } else if (isReadUseCase && !effectiveTx.readOnly()) {
          violations.add(
              methodId + ": Get*/List* UseCase must use @Transactional(readOnly = true)");
        }
      }
    }

    assertThat(violations).isEmpty();
  }

  @Test
  void enforcesFlywayNamingAndStagingProductionProfileSecurityDefaults() throws IOException {
    final Path migrationDir = Path.of("src/main/resources/db/migration");
    final List<String> badMigrations;
    try (Stream<Path> files = Files.list(migrationDir)) {
      badMigrations =
          files
              .filter(Files::isRegularFile)
              .map(p -> p.getFileName().toString())
              .filter(name -> !FLYWAY_FILENAME.matcher(name).matches())
              .sorted()
              .toList();
    }
    assertThat(badMigrations)
        .as("Flyway migrations must use UTC yyyyMMddHHmmss__lowercase_snake_case.sql")
        .isEmpty();

    for (final String profile : List.of("staging", "prod")) {
      final Properties props =
          PropertiesLoaderUtils.loadProperties(
              new FileSystemResource("src/main/resources/application-" + profile + ".properties"));
      assertThat(props.getProperty("springdoc.api-docs.enabled"))
          .as("Swagger API docs must be disabled in %s", profile)
          .isEqualTo("false");
      assertThat(props.getProperty("springdoc.swagger-ui.enabled"))
          .as("Swagger UI must be disabled in %s", profile)
          .isEqualTo("false");
    }

    final Properties prodProps =
        PropertiesLoaderUtils.loadProperties(
            new FileSystemResource("src/main/resources/application-prod.properties"));
    assertThat(prodProps.getProperty("logging.level.ar.edu.utn.frvm.typeit"))
        .as("Production application logging must not run at DEBUG")
        .isEqualTo("INFO");
  }

  private static boolean hasSecurityAnnotation(final java.lang.reflect.AnnotatedElement element) {
    return AnnotatedElementUtils.hasAnnotation(element, RequiresPermission.class)
        || AnnotatedElementUtils.hasAnnotation(element, RequiresAnyPermission.class)
        || AnnotatedElementUtils.hasAnnotation(element, RequiresPlatformRole.class)
        || AnnotatedElementUtils.hasAnnotation(element, RequiresInstitutionAccess.class)
        || AnnotatedElementUtils.hasAnnotation(element, PreAuthorize.class);
  }

  private static Class<?> resolveClass(final @org.jspecify.annotations.Nullable String className) {
    return ClassUtils.resolveClassName(
        Objects.requireNonNull(className), ArchitectureConventionTest.class.getClassLoader());
  }
}
