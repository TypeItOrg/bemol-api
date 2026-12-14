package ar.edu.utn.frvm.typeit.bemol_api.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Enforces AST-level code hygiene, encapsulation, and logging invariants in production Java. */
class SourceHygieneTest {
  private static final Path MAIN_JAVA = Path.of("src/main/java");
  private static final Pattern STRUCTURED_LOG_PREFIX = Pattern.compile("^\\[[A-Za-z0-9_.-]+] .+");
  private static final Set<String> LOG_METHODS = Set.of("trace", "debug", "info", "warn", "error");
  private static final Set<String> FORBIDDEN_LOG_IDENTIFIERS =
      Set.of(
          "password",
          "jwt",
          "token",
          "accesstoken",
          "refreshtoken",
          "authorization",
          "cookie",
          "secret",
          "documentnumber",
          "email",
          "phonenumber");
  private static final Set<String> CLASS_SETTER_ENTITY_ALLOWLIST =
      Set.of(
          "ApplicantEducationBackground",
          "ApplicantHealthInclusion",
          "ApplicantPreference",
          "ApplicantResponsible",
          "City",
          "Country",
          "Province",
          "Student");

  private static List<ParsedSource> parsedSources = List.of();

  private record ParsedSource(String relativePath, CompilationUnitTree unit) {}

  @BeforeAll
  static void parseAllMainJavaSources() throws IOException {
    final List<Path> javaFiles;
    try (Stream<Path> walk = Files.walk(MAIN_JAVA)) {
      javaFiles = walk.filter(p -> p.toString().endsWith(".java")).sorted().toList();
    }

    final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    assertThat(compiler).as("JDK JavaCompiler must be available").isNotNull();

    final List<ParsedSource> parsed = new ArrayList<>(javaFiles.size());
    try (StandardJavaFileManager fileManager =
        compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
      final Iterable<? extends JavaFileObject> fileObjects =
          fileManager.getJavaFileObjectsFromPaths(javaFiles);
      final JavacTask task =
          (JavacTask)
              compiler.getTask(
                  null, fileManager, null, List.of("--release", "21"), null, fileObjects);
      final Path absoluteRoot = MAIN_JAVA.toAbsolutePath().normalize();
      for (final CompilationUnitTree unit : task.parse()) {
        final Path sourcePath = Path.of(unit.getSourceFile().toUri()).toAbsolutePath().normalize();
        final String rel = absoluteRoot.relativize(sourcePath).toString().replace('\\', '/');
        parsed.add(new ParsedSource(rel, unit));
      }
    }
    parsedSources = List.copyOf(parsed);
    assertThat(parsedSources).isNotEmpty();
  }

  @Test
  void forbidsNestedTernaryExpressions() {
    final List<String> violations = new ArrayList<>();
    for (final ParsedSource source : parsedSources) {
      new TreeScanner<Void, Boolean>() {
        @Override
        public Void visitLambdaExpression(
            final LambdaExpressionTree node, final Boolean insideTernary) {
          return super.visitLambdaExpression(node, Boolean.FALSE);
        }

        @Override
        public Void visitConditionalExpression(
            final ConditionalExpressionTree node, final Boolean insideTernary) {
          if (Boolean.TRUE.equals(insideTernary)) {
            violations.add(source.relativePath() + ": nested ternary -> " + node);
          }
          return super.visitConditionalExpression(node, Boolean.TRUE);
        }
      }.scan(source.unit(), Boolean.FALSE);
    }
    assertThat(violations).isEmpty();
  }

  @Test
  void forbidsDataAndUnrestrictedClassLevelSettersOnBehavioralEntities() {
    final List<String> violations = new ArrayList<>();
    final Set<String> seenAllowed = new TreeSet<>();

    for (final ParsedSource source : parsedSources) {
      new TreeScanner<Void, Void>() {
        @Override
        public Void visitClass(final ClassTree node, final Void unused) {
          final Set<String> annotations =
              simpleAnnotationNames(node.getModifiers().getAnnotations());
          if (annotations.contains("Entity")) {
            final String name = node.getSimpleName().toString();
            if (annotations.contains("Data")) {
              violations.add(source.relativePath() + ": @Entity must not use @Data");
            }
            if (annotations.contains("Setter")) {
              if (CLASS_SETTER_ENTITY_ALLOWLIST.contains(name)) {
                seenAllowed.add(name);
              } else {
                violations.add(
                    source.relativePath()
                        + ": behavioral @Entity must not use class-level @Setter ("
                        + name
                        + ")");
              }
            }
          }
          return super.visitClass(node, unused);
        }
      }.scan(source.unit(), null);
    }

    for (final String allowed : CLASS_SETTER_ENTITY_ALLOWLIST) {
      if (!seenAllowed.contains(allowed)) {
        violations.add("Stale CLASS_SETTER_ENTITY_ALLOWLIST entry: " + allowed);
      }
    }
    assertThat(violations).isEmpty();
  }

  @Test
  void keepsEntitiesDecoupledFromInfrastructureAndExceptionsDecoupledFromSpringWeb() {
    final List<String> violations = new ArrayList<>();

    for (final ParsedSource source : parsedSources) {
      final boolean isEntityPackage = source.relativePath().contains("/entities/");
      final boolean isExceptionFile = source.relativePath().endsWith("Exception.java");
      if (!isEntityPackage && !isExceptionFile) {
        continue;
      }

      for (final ImportTree imp : source.unit().getImports()) {
        final String target = imp.getQualifiedIdentifier().toString();
        if (isEntityPackage
            && (target.contains(".interfaces.")
                || target.contains(".services.")
                || target.startsWith("org.springframework.transaction.")
                || target.startsWith("org.springframework.cache.")
                || target.startsWith("org.springframework.mail."))) {
          violations.add(source.relativePath() + ": entity imports forbidden dependency " + target);
        }
        if (isExceptionFile
            && (target.startsWith("org.springframework.web.")
                || target.startsWith("org.springframework.http."))) {
          violations.add(
              source.relativePath() + ": exception depends on Spring Web/HTTP " + target);
        }
      }
    }
    assertThat(violations).isEmpty();
  }

  @Test
  void enforcesSlf4jStructuredMessagesAndForbidsLoggingSecretsOrPii() {
    final List<String> violations = new ArrayList<>();

    for (final ParsedSource source : parsedSources) {
      new TreeScanner<Void, Void>() {
        @Override
        public Void visitMethodInvocation(final MethodInvocationTree node, final Void unused) {
          if (node.getMethodSelect() instanceof MemberSelectTree select) {
            final String methodName = select.getIdentifier().toString();
            final String receiver = select.getExpression().toString();

            if ("LoggerFactory".equals(receiver) && "getLogger".equals(methodName)) {
              violations.add(
                  source.relativePath() + ": use Lombok @Slf4j instead of LoggerFactory");
            }

            if ("log".equals(receiver)
                && LOG_METHODS.contains(methodName)
                && !node.getArguments().isEmpty()) {
              final ExpressionTree messageArg = node.getArguments().getFirst();
              if (messageArg instanceof BinaryTree binary && binary.getKind() == Tree.Kind.PLUS) {
                violations.add(source.relativePath() + ": log message uses + concatenation");
              } else if (messageArg instanceof LiteralTree literal
                  && literal.getValue() instanceof String msg) {
                if (!STRUCTURED_LOG_PREFIX.matcher(msg).matches()) {
                  violations.add(
                      source.relativePath()
                          + ": log message missing '[Context] ' prefix -> "
                          + msg);
                }
              }

              for (int i = 1; i < node.getArguments().size(); i++) {
                checkLogArgumentForSensitiveData(
                    source.relativePath(), node.getArguments().get(i), violations);
              }
            }
          }
          return super.visitMethodInvocation(node, unused);
        }
      }.scan(source.unit(), null);
    }

    assertThat(violations).isEmpty();
  }

  private static void checkLogArgumentForSensitiveData(
      final String relativePath, final ExpressionTree arg, final List<String> violations) {
    new TreeScanner<Void, Void>() {
      @Override
      public Void visitIdentifier(final IdentifierTree node, final Void unused) {
        final String lower = node.getName().toString().toLowerCase(java.util.Locale.ROOT);
        if (FORBIDDEN_LOG_IDENTIFIERS.contains(lower)) {
          violations.add(
              relativePath + ": sensitive/PII identifier passed to log.* -> " + node.getName());
        }
        return super.visitIdentifier(node, unused);
      }

      @Override
      public Void visitMemberSelect(final MemberSelectTree node, final Void unused) {
        final String lower = node.getIdentifier().toString().toLowerCase(java.util.Locale.ROOT);
        if (FORBIDDEN_LOG_IDENTIFIERS.stream()
            .anyMatch(k -> lower.equals("get" + k) || lower.equals(k))) {
          violations.add(relativePath + ": sensitive/PII accessor passed to log.* -> " + node);
        }
        return super.visitMemberSelect(node, unused);
      }
    }.scan(arg, null);
  }

  private static Set<String> simpleAnnotationNames(
      final List<? extends AnnotationTree> annotations) {
    final Set<String> names = new TreeSet<>();
    for (final AnnotationTree annotation : annotations) {
      final String raw = annotation.getAnnotationType().toString();
      final int dot = raw.lastIndexOf('.');
      names.add(dot >= 0 ? raw.substring(dot + 1) : raw);
    }
    return names;
  }
}
