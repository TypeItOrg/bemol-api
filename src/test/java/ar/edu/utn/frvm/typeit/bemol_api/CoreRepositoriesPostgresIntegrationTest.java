package ar.edu.utn.frvm.typeit.bemol_api;

import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.city;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.country;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.createInstitution;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.createUser;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.institution;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.persist;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.person;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.province;
import static ar.edu.utn.frvm.typeit.bemol_api.support.InstitutionalTestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.PasskeyCredential;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.RefreshToken;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.User;
import ar.edu.utn.frvm.typeit.bemol_api.auth.entities.UserSession;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.PasskeyCredentialRepository;
import ar.edu.utn.frvm.typeit.bemol_api.auth.interfaces.UserRepository;
import ar.edu.utn.frvm.typeit.bemol_api.auth.services.PasskeyCredentialMapper;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.entities.Role;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.entities.RolePermission;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PermissionCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.PlatformRoleCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.RoleScope;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.enums.SystemRoleCode;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.interfaces.PermissionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.interfaces.RolePermissionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.interfaces.RoleRepository;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.InstitutionRoleProvisioner;
import ar.edu.utn.frvm.typeit.bemol_api.authorization.services.PermissionRoleSeed;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.City;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Country;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Institution;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Province;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.InstitutionRepository;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.PlatformDashboardSummaryCounts;
import jakarta.persistence.EntityManager;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

@Order(2)
@Transactional
class CoreRepositoriesPostgresIntegrationTest extends DatabaseMigrationTestSupport {

  @Autowired private EntityManager entityManager;
  @Autowired private InstitutionRepository institutionRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private PasskeyCredentialRepository passkeyCredentialRepository;
  @Autowired private RoleRepository roleRepository;
  @Autowired private PermissionRepository permissionRepository;
  @Autowired private RolePermissionRepository rolePermissionRepository;
  @Autowired private PermissionRoleSeed permissionRoleSeed;
  @Autowired private InstitutionRoleProvisioner institutionRoleProvisioner;

  @Test
  @DisplayName(
      "InstitutionRepository filters, loads location, counts by UTC month, and sorts recent")
  void institutionRepositoryQueriesFilterAggregateAndSortOnPostgres() {
    final PlatformDashboardSummaryCounts baseline =
        institutionRepository.getPlatformDashboardSummaryCounts();

    final Institution active = createInstitution(entityManager, "repo-active-" + UUID.randomUUID());
    active.rename("Conservatorio Superior de Música Único " + UUID.randomUUID());
    entityManager.merge(active);

    final Institution inactive =
        createInstitution(entityManager, "repo-inactive-" + UUID.randomUUID());
    inactive.updateStatus(false);
    entityManager.merge(inactive);

    createUser(entityManager, active, "91111111");
    final User disabled = createUser(entityManager, active, "92222222");
    disabled.updateAccess(false);
    final User deletedPerson = createUser(entityManager, active, "93333333");
    deletedPerson.getPerson().delete();
    createUser(entityManager, inactive, "94444444");
    entityManager.flush();
    entityManager.clear();

    final var allPage = institutionRepository.findAllWithLocation(PageRequest.of(0, 50));
    assertThat(allPage.getContent())
        .extracting(inst -> inst.getId())
        .contains(active.getId(), inactive.getId());

    final var filtered =
        institutionRepository.findWithLocationByFilters(
            "musica unico", true, PageRequest.of(0, 10));
    assertThat(filtered.getContent()).extracting(inst -> inst.getId()).contains(active.getId());
    assertThat(filtered.getContent().getFirst().getCity().getProvince().getCountry().getIsoCode())
        .isNotBlank();

    final Institution loaded =
        institutionRepository.findWithLocationById(active.getId()).orElseThrow();
    assertThat(loaded.getCity().getName()).isEqualTo("Villa Maria");
    assertThat(loaded.getCity().getProvince().getName()).isEqualTo("Cordoba");

    final PlatformDashboardSummaryCounts after =
        institutionRepository.getPlatformDashboardSummaryCounts();
    assertThat(after.getInstitutions() - baseline.getInstitutions()).isEqualTo(2);
    assertThat(after.getActiveInstitutions() - baseline.getActiveInstitutions()).isEqualTo(1);
    assertThat(after.getPeople() - baseline.getPeople()).isEqualTo(3);
    assertThat(after.getUsersWithAccess() - baseline.getUsersWithAccess()).isEqualTo(1);

    final Institution june = createInstitution(entityManager, "utc-june-" + UUID.randomUUID());
    final Institution july = createInstitution(entityManager, "utc-july-" + UUID.randomUUID());
    entityManager.flush();
    updateCreatedAt(june, Instant.parse("2099-06-30T23:30:00Z"));
    updateCreatedAt(july, Instant.parse("2099-07-01T00:30:00Z"));
    entityManager.clear();

    final var monthly =
        institutionRepository.countCreatedByMonth(
            Instant.parse("2099-06-01T00:00:00Z"), Instant.parse("2099-08-01T00:00:00Z"));
    assertThat(monthly)
        .extracting(m -> m.getYear(), m -> m.getMonth(), m -> m.getInstitutionCount())
        .containsExactly(tuple(2099, 6, 1L), tuple(2099, 7, 1L));

    final String prefix = "recent-" + UUID.randomUUID().toString().substring(0, 6) + "-";
    for (int i = 0; i < 6; i++) {
      final Institution item = createInstitution(entityManager, prefix + i);
      entityManager.flush();
      updateCreatedAt(item, Instant.parse("2099-08-0" + (i + 1) + "T10:00:00Z"));
    }
    entityManager.clear();

    final var top5 = institutionRepository.findTop5ByOrderByCreatedAtDesc();
    assertThat(top5)
        .extracting(inst -> inst.getName())
        .containsExactly(prefix + 5, prefix + 4, prefix + 3, prefix + 2, prefix + 1);
  }

  @Test
  @DisplayName("UserRepository isolates tenants, handles soft-deleted reuse, and counts access")
  void userRepositoryIsolatesTenantsSoftDeletesAndCountsAccess() {
    final long baselineAccess = userRepository.countUsersWithAccess();
    final Institution first = createInstitution(entityManager, "user-first-" + UUID.randomUUID());
    final Institution second = createInstitution(entityManager, "user-second-" + UUID.randomUUID());
    final Institution inactive =
        createInstitution(entityManager, "user-inactive-" + UUID.randomUUID());
    inactive.updateStatus(false);

    final User u1 = createUser(entityManager, first, "81234567");
    final User u2 = createUser(entityManager, second, "81234567");
    final User disabled = createUser(entityManager, first, "87654321");
    disabled.updateAccess(false);
    final User deleted = createUser(entityManager, first, "83333333");
    entityManager.flush();
    deleted.getPerson().delete();
    entityManager.flush();
    final User reused = createUser(entityManager, first, "83333333");
    createUser(entityManager, inactive, "84444444");
    entityManager.flush();
    entityManager.clear();

    assertThat(
            userRepository.findByPersonDocumentNumberAndInstitution_Id("81234567", first.getId()))
        .get()
        .extracting(u -> u.getId())
        .isEqualTo(u1.getId());
    assertThat(
            userRepository.findByPersonDocumentNumberAndInstitution_Id("81234567", second.getId()))
        .get()
        .extracting(u -> u.getId())
        .isEqualTo(u2.getId());
    assertThat(
            userRepository.existsByPersonDocumentNumberAndInstitution_Id(
                "87654321", second.getId()))
        .isFalse();

    assertThat(
            userRepository.findWithPersonAndInstitutionByPersonDocumentNumberAndInstitution_Id(
                "83333333", first.getId()))
        .map(u -> u.getId())
        .contains(reused.getId());

    final User recovery =
        userRepository
            .findWithPersonAndInstitutionForPasswordRecovery("81234567", first.getId())
            .orElseThrow();
    assertThat(Hibernate.isInitialized(recovery.getPerson())).isTrue();
    assertThat(Hibernate.isInitialized(recovery.getInstitution())).isTrue();

    final var enabledByInst =
        userRepository.countEnabledUsersByInstitutionIdIn(List.of(first.getId(), second.getId()));
    assertThat(enabledByInst)
        .extracting(c -> c.getInstitutionId(), c -> c.getUserCount())
        .containsExactlyInAnyOrder(tuple(first.getId(), 3L), tuple(second.getId(), 1L));
    assertThat(userRepository.countUsersWithAccess() - baselineAccess).isEqualTo(3L);
  }

  @Test
  @DisplayName("PasskeyCredentialRepository enforces ownership, uniqueness, large ids, and handles")
  void passkeyCredentialRepositoryEnforcesOwnershipUniquenessLargeIdsAndOpaqueHandles() {
    final Institution inst = createInstitution(entityManager, "passkey-repo-" + UUID.randomUUID());
    final User owner = createUser(entityManager, inst, "71234567");
    final User other = createUser(entityManager, inst, "78765432");
    final byte[] canonicalHandle = owner.ensureWebAuthnUserHandle(new SecureRandom());
    userRepository.save(owner);

    final PasskeyCredential active =
        passkeyCredentialRepository.saveAndFlush(detachedCredential(owner, "cred-active"));
    final PasskeyCredential revoked = detachedCredential(owner, "cred-revoked");
    revoked.revoke(Instant.now());
    passkeyCredentialRepository.saveAndFlush(revoked);

    assertThat(passkeyCredentialRepository.findActiveByUserId(owner.getId()))
        .extracting(c -> c.getCredentialId())
        .containsExactly("cred-active");
    assertThat(passkeyCredentialRepository.countActiveByUserId(owner.getId())).isEqualTo(1L);
    assertThat(passkeyCredentialRepository.existsActiveByUserId(owner.getId())).isTrue();
    assertThat(passkeyCredentialRepository.findWithLockByIdAndUserId(active.getId(), owner.getId()))
        .isPresent();
    assertThat(passkeyCredentialRepository.findWithLockByIdAndUserId(active.getId(), other.getId()))
        .isEmpty();

    assertThat(canonicalHandle).hasSize(32);
    assertThat(userRepository.findByWebauthnUserHandle(canonicalHandle.clone()))
        .map(u -> u.getId())
        .contains(owner.getId());

    final String largeId = "A".repeat(300);
    passkeyCredentialRepository.saveAndFlush(detachedCredential(owner, largeId));
    entityManager.clear();

    final PasskeyCredential reloaded =
        passkeyCredentialRepository.findByCredentialId(largeId).orElseThrow();
    assertThat(reloaded.getCredentialId()).isEqualTo(largeId);
    assertThat(new PasskeyCredentialMapper().toRecord(reloaded).getUserEntityUserId().getBytes())
        .isEqualTo(canonicalHandle);

    assertThatThrownBy(
            () ->
                passkeyCredentialRepository.saveAndFlush(detachedCredential(owner, "cred-revoked")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName(
      "RoleRepository filters platform roles by accent-insensitive search, tenant, and flag")
  void roleRepositoryFiltersAcrossInstitutionsAndBySystemFlag() {
    final Institution first = createInstitution(entityManager, "role-boero-" + UUID.randomUUID());
    first.rename("Boero");
    final Institution second =
        createInstitution(entityManager, "role-alberdi-" + UUID.randomUUID());
    second.rename("Alberdi");
    final String uniqueDirection = "Dirección " + UUID.randomUUID().toString().substring(0, 6);
    persist(entityManager, role("Docentes", first, true));
    persist(entityManager, role("Preceptores", first, false));
    persist(entityManager, role(uniqueDirection, first, false));
    persist(entityManager, role("Docentes", second, true));
    entityManager.flush();
    entityManager.clear();

    final var bySearch =
        roleRepository.findPlatformRoles(
            RoleScope.INSTITUTION,
            null,
            null,
            uniqueDirection.replace("ó", "o").toLowerCase(java.util.Locale.ROOT),
            PageRequest.of(0, 10, Sort.by(Sort.Order.asc("institution.name"))));
    assertThat(bySearch.getContent()).hasSize(1);
    assertThat(bySearch.getContent().getFirst().getName()).isEqualTo(uniqueDirection);

    final var byInstitution =
        roleRepository.findPlatformRoles(
            RoleScope.INSTITUTION,
            first.getId(),
            false,
            null,
            PageRequest.of(0, 10, Sort.by("name")));
    assertThat(byInstitution.getContent())
        .extracting(r -> r.getName())
        .containsExactly(uniqueDirection, "Preceptores");
  }

  @Test
  @DisplayName(
      "PermissionRoleSeed is idempotent, restores authority/applicant, and provisions in bulk")
  void permissionRoleSeedIsIdempotentPreservesCustomizationsAndProvisionsInBulk() {
    permissionRoleSeed.run(new DefaultApplicationArguments());
    final var inst = createInstitution(entityManager, "seed-policy-" + UUID.randomUUID());
    institutionRoleProvisioner.provision(inst);

    assertThat(permissionRepository.count()).isEqualTo(PermissionCode.values().length);
    assertThat(
            roleRepository.findByScopeAndCodeAndInstitutionIsNull(
                RoleScope.PLATFORM, PlatformRoleCode.PLATFORM_ADMIN.name()))
        .isPresent();

    final var authority =
        roleRepository
            .findByScopeAndCodeAndInstitution_Id(
                RoleScope.INSTITUTION, SystemRoleCode.INSTITUTIONAL_AUTHORITY.name(), inst.getId())
            .orElseThrow();
    rolePermissionRepository.deleteAll(rolePermissionRepository.findByRole_Id(authority.getId()));
    final var student =
        roleRepository
            .findByScopeAndCodeAndInstitution_Id(
                RoleScope.INSTITUTION, SystemRoleCode.STUDENT.name(), inst.getId())
            .orElseThrow();
    rolePermissionRepository.deleteAll(rolePermissionRepository.findByRole_Id(student.getId()));
    final var applicantTemplate =
        roleRepository
            .findByScopeAndCodeAndInstitutionIsNull(
                RoleScope.INSTITUTION, SystemRoleCode.APPLICANT.name())
            .orElseThrow();
    rolePermissionRepository.deleteAll(
        rolePermissionRepository.findByRole_Id(applicantTemplate.getId()));
    rolePermissionRepository.save(
        RolePermission.of(
            applicantTemplate,
            permissionRepository.findByCode(PermissionCode.SHIFT_READ.getCode()).orElseThrow()));
    entityManager.flush();
    entityManager.clear();

    permissionRoleSeed.run(new DefaultApplicationArguments());
    final long countAfterFirstRun = rolePermissionRepository.count();
    permissionRoleSeed.run(new DefaultApplicationArguments());

    assertThat(rolePermissionRepository.count()).isEqualTo(countAfterFirstRun);
    assertThat(rolePermissionRepository.findPermissionCodesByRoleIds(List.of(authority.getId())))
        .containsExactlyInAnyOrderElementsOf(
            Arrays.stream(PermissionCode.values()).map(c -> c.getCode()).toList());
    assertThat(rolePermissionRepository.findByRole_Id(student.getId())).isEmpty();
    assertThat(
            rolePermissionRepository.findPermissionCodesByRoleIds(
                List.of(applicantTemplate.getId())))
        .containsExactlyInAnyOrder(
            PermissionCode.ACADEMIC_OFFER_READ.getCode(),
            PermissionCode.OWN_ENROLLMENT_APPLICATION_READ.getCode(),
            PermissionCode.OWN_ENROLLMENT_APPLICATION_MANAGE.getCode());

    final var adminTemplate =
        roleRepository
            .findByScopeAndCodeAndInstitutionIsNull(
                RoleScope.INSTITUTION, SystemRoleCode.ADMINISTRATIVE.name())
            .orElseThrow();
    final Set<String> adminCodes =
        rolePermissionRepository.findByRole_Id(adminTemplate.getId()).stream()
            .map(rp -> rp.getPermission().getCode())
            .collect(Collectors.toSet());
    assertThat(adminCodes)
        .contains(
            PermissionCode.ENROLLMENT_APPLICATION_READ.getCode(),
            PermissionCode.ENROLLMENT_APPLICATION_APPROVE.getCode(),
            PermissionCode.ENROLLMENT_APPLICATION_REJECT.getCode(),
            PermissionCode.GUARDIAN_LINK_REVIEW.getCode());

    entityManager.flush();
    entityManager.clear();
    final var statistics =
        entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    final boolean wasEnabled = statistics.isStatisticsEnabled();
    statistics.setStatisticsEnabled(true);
    statistics.clear();
    try {
      institutionRoleProvisioner.provision(inst);
      assertThat(statistics.getPrepareStatementCount()).isLessThan(12);
    } finally {
      statistics.setStatisticsEnabled(wasEnabled);
    }
  }

  @Test
  @DisplayName("JPA auditing assigns UUIDv7 identifiers and populates Instant audit timestamps")
  void auditingGeneratesUuidV7AndPopulatesTimestamps() {
    final String suffix = UUID.randomUUID().toString().substring(0, 8);
    final Country savedCountry =
        persist(
            entityManager,
            country("Z" + suffix.substring(0, 2).toUpperCase(java.util.Locale.ROOT)));
    final Province savedProvince = persist(entityManager, province(savedCountry, suffix));
    final City savedCity = persist(entityManager, city(savedProvince, suffix));
    final Institution savedInstitution =
        persist(entityManager, institution(savedCity, "audit-" + suffix));
    final Person savedPerson = persist(entityManager, person(savedInstitution, "61234567"));
    final User savedUser = persist(entityManager, user(savedInstitution, savedPerson));
    final UserSession savedSession =
        persist(
            entityManager,
            UserSession.builder()
                .userId(savedUser.getId())
                .ipAddress("192.0.2.10")
                .userAgent("auditing-test")
                .rememberMe(true)
                .build());
    final Instant expiresAt = Instant.parse("2026-12-01T18:45:30.123456Z");
    final RefreshToken savedRefresh =
        persist(
            entityManager,
            RefreshToken.builder()
                .sessionId(savedSession.getId())
                .tokenHash("refresh-hash-" + suffix)
                .familyId(UUID.randomUUID().toString())
                .expiresAt(expiresAt)
                .build());
    entityManager.flush();

    assertThat(savedCountry.getId().version()).isEqualTo(7);
    assertThat(savedInstitution.getId().version()).isEqualTo(7);
    assertThat(savedUser.getId().version()).isEqualTo(7);
    assertThat(savedSession.getId().version()).isEqualTo(7);
    assertThat(savedRefresh.getId().version()).isEqualTo(7);
    assertThat(savedUser.getCreatedAt()).isNotNull();
    assertThat(savedUser.getUpdatedAt()).isEqualTo(savedUser.getCreatedAt());
    assertThat(savedSession.getStartedAt()).isNotNull();
    assertThat(savedRefresh.getCreatedAt()).isNotNull();
    assertThat(savedRefresh.getExpiresAt()).isEqualTo(expiresAt);
  }

  private void updateCreatedAt(final Institution target, final Instant createdAt) {
    entityManager
        .createQuery(
            "UPDATE Institution institution SET institution.createdAt = :createdAt WHERE institution.id = :id")
        .setParameter("createdAt", createdAt)
        .setParameter("id", target.getId())
        .executeUpdate();
  }

  private static PasskeyCredential detachedCredential(final User owner, final String credentialId) {
    return PasskeyCredential.builder()
        .user(owner)
        .credentialId(credentialId)
        .publicKeyCose(new byte[] {1, 2, 3})
        .userHandle(new byte[] {4, 5, 6, 7})
        .label("Key " + UUID.randomUUID())
        .build();
  }

  private static Role role(final String name, final Institution inst, final boolean system) {
    return Role.builder()
        .code((system ? "SYSTEM_" : "CUSTOM_") + UUID.randomUUID().toString().substring(0, 8))
        .name(name)
        .scope(RoleScope.INSTITUTION)
        .system(system)
        .institution(inst)
        .build();
  }
}
