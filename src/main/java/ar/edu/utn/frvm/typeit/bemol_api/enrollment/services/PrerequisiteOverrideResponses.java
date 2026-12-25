package ar.edu.utn.frvm.typeit.bemol_api.enrollment.services;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.entities.CoursePrerequisiteDecision;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.PrerequisiteOverrideResponse;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.entities.Person;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.interfaces.PersonRepository;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrerequisiteOverrideResponses {
  private final PersonRepository people;

  public PrerequisiteOverrideResponse from(final CoursePrerequisiteDecision decision) {
    return from(decision.getInstitutionId(), List.of(decision)).getFirst();
  }

  public List<PrerequisiteOverrideResponse> from(
      final UUID institutionId, final List<CoursePrerequisiteDecision> decisions) {
    if (decisions.isEmpty()) {
      return List.of();
    }
    final var ids =
        decisions.stream()
            .map(CoursePrerequisiteDecision::getAuthorityPersonId)
            .distinct()
            .toList();
    final var names =
        people.findByInstitution_IdAndIdIn(institutionId, ids).stream()
            .collect(
                Collectors.toMap(
                    Person::getId, person -> person.getFirstName() + " " + person.getLastName()));
    return decisions.stream()
        .map(
            decision ->
                PrerequisiteOverrideResponse.from(
                    decision, names.get(decision.getAuthorityPersonId())))
        .toList();
  }
}
