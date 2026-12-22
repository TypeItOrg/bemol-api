package ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads;

import ar.edu.utn.frvm.typeit.bemol_api.enrollment.enums.EnrollmentApplicationStatus;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.enums.PersonSex;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(
    requiredProperties = {
      "applicationId",
      "status",
      "academicYear",
      "applicantFullName",
      "documentNumber",
      "age",
      "sex",
      "sexLabel",
      "nationality",
      "secondaryEducationStatus",
      "trainingPathId",
      "trainingPathName",
      "levelNames",
      "shift",
      "allowsPhotoAndVoiceDiffusion",
      "photoAndVoiceAuthorization",
      "spaces"
    })
public record DetailedEnrollmentRowResponse(
    UUID applicationId,
    EnrollmentApplicationStatus status,
    @Schema(nullable = true) @Nullable Integer academicYear,
    String applicantFullName,
    String documentNumber,
    @Schema(nullable = true) @Nullable Integer age,
    @Schema(nullable = true) @Nullable PersonSex sex,
    String sexLabel,
    String nationality,
    String secondaryEducationStatus,
    UUID trainingPathId,
    String trainingPathName,
    List<String> levelNames,
    String shift,
    @Schema(nullable = true) @Nullable Boolean allowsPhotoAndVoiceDiffusion,
    String photoAndVoiceAuthorization,
    List<DetailedEnrollmentSpaceResponse> spaces) {}
