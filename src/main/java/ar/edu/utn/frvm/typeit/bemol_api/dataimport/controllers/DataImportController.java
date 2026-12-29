package ar.edu.utn.frvm.typeit.bemol_api.dataimport.controllers;

import ar.edu.utn.frvm.typeit.bemol_api.authorization.RequiresInstitutionAccess;
import ar.edu.utn.frvm.typeit.bemol_api.common.web.Version;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions.DataImportException;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportResult;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.services.DataImportAccess;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.services.DataImportUseCase;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.exceptions.EnrollmentValidationException;
import ar.edu.utn.frvm.typeit.bemol_api.institutional.exceptions.PersonAlreadyExistsException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartHttpServletRequest;

@RestController
@RequestMapping("/institutions/{institutionId}/data-imports/{type}")
@RequiresInstitutionAccess
@RequiredArgsConstructor
public class DataImportController {
  private static final MediaType XLSX =
      MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

  private final DataImportAccess access;
  private final DataImportUseCase imports;

  @GetMapping(value = "/template", version = Version.V1)
  public ResponseEntity<byte[]> template(
      @PathVariable UUID institutionId,
      @PathVariable String type,
      @RequestParam(required = false) @Nullable UUID trainingPathId,
      @RequestParam(required = false) @Nullable Integer year) {
    var kind = ImportType.parse(type);
    var file = imports.template(kind, institutionId, trainingPathId, year);
    var disposition = ContentDisposition.attachment().filename(kind.getPath() + ".xlsx").build();
    return ResponseEntity.ok()
        .contentType(XLSX)
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .body(file);
  }

  @GetMapping(value = "/years", version = Version.V1)
  public List<Integer> years(@PathVariable UUID institutionId, @PathVariable String type) {
    if (ImportType.parse(type) != ImportType.COURSE_ENROLLMENTS) {
      throw DataImportException.invalid(
          "INVALID_IMPORT_TYPE", "El tipo de importación no usa ciclos lectivos.");
    }
    return imports.years(institutionId);
  }

  @PostMapping(
      value = "/validate",
      version = Version.V1,
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ImportPreview> validate(
      @PathVariable UUID institutionId, @PathVariable String type, HttpServletRequest request) {
    var kind = ImportType.parse(type);
    access.require(kind, institutionId);
    var multipart = multipart(request);
    var preview = imports.validate(kind, institutionId, read(multipart));
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(preview);
  }

  @PostMapping(
      value = "/confirm",
      version = Version.V1,
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ImportResult confirm(
      @PathVariable UUID institutionId, @PathVariable String type, HttpServletRequest request) {
    var kind = ImportType.parse(type);
    access.require(kind, institutionId);
    var multipart = multipart(request);
    var file = read(multipart);
    var validation = id(multipart.getParameter("validationId"));
    try {
      return imports.confirm(kind, institutionId, validation, file);
    } catch (DataIntegrityViolationException
        | EnrollmentValidationException
        | PersonAlreadyExistsException exception) {
      throw DataImportException.conflict(
          "IMPORT_STATE_CHANGED", "El lote no se aplicó. Volvé a validar el archivo.");
    }
  }

  private MultipartHttpServletRequest multipart(HttpServletRequest request) {
    if (request instanceof MultipartHttpServletRequest multipart) {
      return multipart;
    }
    throw invalidUpload();
  }

  private byte[] read(MultipartHttpServletRequest multipart) {
    try {
      var files = multipart.getFiles("file");
      if (files.size() != 1) {
        throw invalidUpload();
      }
      var file = files.getFirst();
      var name = file.getOriginalFilename();
      if (name == null
          || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")
          || file.isEmpty()
          || file.getSize() > ImportType.MAX_BYTES) {
        throw invalidUpload();
      }
      return file.getBytes();
    } catch (IOException | MaxUploadSizeExceededException exception) {
      throw invalidUpload();
    }
  }

  private UUID id(@Nullable String value) {
    if (value != null && value.length() == 36) {
      try {
        return UUID.fromString(value);
      } catch (IllegalArgumentException exception) {
        throw DataImportException.invalid(
            "INVALID_VALIDATION", "Identificador de validación inválido.");
      }
    }
    throw DataImportException.invalid(
        "INVALID_VALIDATION", "Identificador de validación inválido.");
  }

  private DataImportException invalidUpload() {
    return DataImportException.invalid(
        "INVALID_UPLOAD", "Seleccioná un único archivo .xlsx de hasta 5 MiB.");
  }
}
