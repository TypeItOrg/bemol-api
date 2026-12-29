package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import static ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType.MAX_BYTES;
import static ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType.MAX_ROWS;
import static ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType.VERSION;

import ar.edu.utn.frvm.typeit.bemol_api.dataimport.exceptions.DataImportException;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportPreview.Issue;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.payloads.ImportType;
import ar.edu.utn.frvm.typeit.bemol_api.dataimport.services.ImportWorkbookLabels.Choice;
import ar.edu.utn.frvm.typeit.bemol_api.enrollment.payloads.ImportedEnrollmentStatus;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.SheetVisibility;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class ImportWorkbook {
  private static final String META = "Metadatos";
  private static final String CATALOG = "Catalogos";
  private static final String HELP = "Instrucciones";
  private static final int MAX_EXPANDED = 24 * 1024 * 1024;
  private static final int MAX_CELLS = 220_000;
  private static final int MAX_CATALOG = 20_000;

  public record InputRow(int number, List<String> cells, List<String> displayCells) {
    public String value(int column) {
      return column < cells.size() ? cells.get(column) : "";
    }
  }

  public record Input(List<InputRow> rows, List<Issue> issues) {}

  public byte[] template(
      ImportType type,
      UUID institution,
      Instant generatedAt,
      List<String> countries,
      List<ImportCatalog.CourseOptions> courses,
      List<String> students) {
    try (var workbook = new XSSFWorkbook();
        var output = new ByteArrayOutputStream()) {
      var input = workbook.createSheet(type.getSheet());
      var help = workbook.createSheet(HELP);
      var meta = workbook.createSheet(META);
      var catalog = workbook.createSheet(CATALOG);
      var wrapped = workbook.createCellStyle();
      wrapped.setWrapText(true);
      wrapped.setVerticalAlignment(VerticalAlignment.TOP);
      var text = workbook.createCellStyle();
      text.cloneStyleFrom(wrapped);
      text.setDataFormat(workbook.createDataFormat().getFormat("@"));
      formatDataSheet(type, input, wrapped, text);

      var metadata = meta.createRow(0);
      metadata.createCell(0).setCellValue(Integer.toString(VERSION));
      metadata.createCell(1).setCellValue(type.getPath());
      metadata.createCell(2).setCellValue(institution.toString());
      metadata.createCell(3).setCellValue(generatedAt.toString());
      workbook.setSheetVisibility(workbook.getSheetIndex(meta), SheetVisibility.VERY_HIDDEN);
      workbook.setSheetVisibility(workbook.getSheetIndex(catalog), SheetVisibility.HIDDEN);

      help.setColumnWidth(0, 110 * 256);
      help.setDefaultColumnStyle(0, wrapped);
      catalog.setDefaultColumnStyle(0, wrapped);
      help.createRow(0)
          .createCell(0)
          .setCellValue("Completá hasta 2.000 filas y mantené los encabezados.");
      help.createRow(1)
          .createCell(0)
          .setCellValue("Subí el mismo archivo para validar y confirmar.");
      if (type == ImportType.PEOPLE_STUDENTS) {
        help.createRow(2)
            .createCell(0)
            .setCellValue(
                "Alta nueva: DNI de ocho dígitos, nombre, apellido, fecha (AAAA-MM-DD), teléfono y nacionalidad. Correo opcional.");
        help.createRow(3)
            .createCell(0)
            .setCellValue(
                "Persona existente: DNI y los datos que quieras verificar. No se envían invitaciones.");
        var ranges = new CatalogRanges(workbook, catalog);
        list(input, 5, 5, ranges.add(countries));
      } else {
        help.createRow(2)
            .createCell(0)
            .setCellValue(
                "Elegí estudiante, curso y clase. Para cursadas en curso, elegí al menos una asignación y solo una por día.");
        help.createRow(3)
            .createCell(0)
            .setCellValue(
                "Al cambiar el curso o la clase, borrá las selecciones dependientes y volvé a elegirlas.");
        help.createRow(4)
            .createCell(0)
            .setCellValue(
                "Si dejás el estado en blanco, se toma En curso. Podés cargar hasta diez notas de 1 a 10.");
        help.createRow(5)
            .createCell(0)
            .setCellValue(
                "Las cursadas históricas admiten horarios en blanco. Sus notas se guardan publicadas.");
        help.createRow(6)
            .createCell(0)
            .setCellValue(
                "El nombre de cada evaluación es opcional. Las notas de cursadas en curso se guardan como borradores.");
        courseLists(workbook, input, catalog, meta, courses, students);
      }
      for (var row : help) {
        row.getCell(0).setCellStyle(wrapped);
      }
      workbook.write(output);
      var bytes = output.toByteArray();
      if (bytes.length > MAX_BYTES) {
        throw catalogTooLarge();
      }
      return bytes;
    } catch (IOException exception) {
      throw new IllegalStateException("No se pudo generar la plantilla", exception);
    }
  }

  private void formatDataSheet(
      ImportType type, XSSFSheet sheet, CellStyle wrapped, CellStyle text) {
    var headers = type.getHeaders();
    var header = sheet.createRow(0);
    var styles = new CellStyle[headers.size()];
    for (int column = 0; column < headers.size(); column++) {
      var cell = header.createCell(column);
      cell.setCellValue(headers.get(column));
      cell.setCellStyle(wrapped);
      int width = 38;
      if (type == ImportType.PEOPLE_STUDENTS && column == 0) {
        width = 16;
      } else if (type == ImportType.COURSE_ENROLLMENTS
          && column >= ImportType.FIRST_EVALUATION_COLUMN) {
        width = (column - ImportType.FIRST_EVALUATION_COLUMN) % 2 == 0 ? 26 : 12;
      }
      sheet.setColumnWidth(column, width * 256);
      styles[column] =
          column == 0 || (type == ImportType.PEOPLE_STUDENTS && column == 4) ? text : wrapped;
      sheet.setDefaultColumnStyle(column, styles[column]);
    }
    for (int index = 1; index <= MAX_ROWS; index++) {
      var row = sheet.createRow(index);
      for (int column = 0; column < styles.length; column++) {
        row.createCell(column).setCellStyle(styles[column]);
      }
    }
    sheet.createFreezePane(0, 1);
  }

  private void courseLists(
      XSSFWorkbook workbook,
      XSSFSheet input,
      XSSFSheet catalog,
      XSSFSheet metadata,
      List<ImportCatalog.CourseOptions> courses,
      List<String> students) {
    var ranges = new CatalogRanges(workbook, catalog);
    var courseNames = new ArrayList<String>();
    var courseRanges = new ArrayList<String>();
    var classNames = new ArrayList<String>();
    var classRanges = new ArrayList<String>();
    var byCanonical =
        courses.stream()
            .collect(Collectors.toMap(ImportCatalog.CourseOptions::label, Function.identity()));
    var courseLabels =
        ImportWorkbookLabels.displayLabels(
            courses.stream().map(ImportCatalog.CourseOptions::label).toList());
    for (var courseEntry : courseLabels.entrySet()) {
      var visibleCourse = courseEntry.getKey();
      var course = byCanonical.get(courseEntry.getValue());
      courseNames.add(visibleCourse);
      ImportWorkbookLabels.write(metadata, new Choice(visibleCourse, "", ""), course.label());
      var classes = course.classes().values();
      var byClassLabel =
          classes.stream()
              .collect(Collectors.toMap(ImportCatalog.ClassOptions::label, Function.identity()));
      var classLabels =
          ImportWorkbookLabels.displayLabels(
              classes.stream().map(ImportCatalog.ClassOptions::label).toList());
      for (var classEntry : classLabels.entrySet()) {
        var visibleClass = classEntry.getKey();
        var option = byClassLabel.get(classEntry.getValue());
        ImportWorkbookLabels.write(
            metadata, new Choice(visibleCourse, visibleClass, ""), option.label());
        var assignments = ImportWorkbookLabels.displayLabels(option.assignments().keySet());
        classNames.add(visibleCourse + "\n" + visibleClass);
        classRanges.add(ranges.add(List.copyOf(assignments.keySet())));
        assignments.forEach(
            (label, canonical) ->
                ImportWorkbookLabels.write(
                    metadata, new Choice(visibleCourse, visibleClass, label), canonical));
      }
      courseRanges.add(ranges.add(List.copyOf(classLabels.keySet())));
    }
    var courseLookup = ranges.add(courseNames);
    var courseToClasses = ranges.add(courseRanges);
    var classLookup = ranges.add(classNames);
    var classToAssignments = ranges.add(classRanges);

    var studentLabels = ImportWorkbookLabels.displayLabels(students);
    studentLabels.forEach(
        (visible, canonical) ->
            ImportWorkbookLabels.write(metadata, Choice.student(visible), canonical));
    list(input, 0, 0, ranges.add(List.copyOf(studentLabels.keySet())));
    list(
        input,
        ImportType.STATUS_COLUMN,
        ImportType.STATUS_COLUMN,
        ranges.add(
            Arrays.stream(ImportedEnrollmentStatus.values())
                .map(ImportedEnrollmentStatus::label)
                .toList()));
    if (metadata.getLastRowNum() > MAX_CATALOG) {
      throw catalogTooLarge();
    }
    list(input, 1, 1, courseLookup);
    list(input, 2, 2, dependent("$B2", courseLookup, courseToClasses));
    list(
        input,
        3,
        ImportType.STATUS_COLUMN - 1,
        dependent("($B2&CHAR(10)&$C2)", classLookup, classToAssignments));
  }

  private String dependent(String parent, String labels, String ranges) {
    var literal =
        "SUBSTITUTE(SUBSTITUTE(SUBSTITUTE(" + parent + ",\"~\",\"~~\"),\"*\",\"~*\"),\"?\",\"~?\")";
    return "INDIRECT(IFERROR(INDEX("
        + ranges
        + ",MATCH("
        + literal
        + ","
        + labels
        + ",0)),\"ImportEmpty\"))";
  }

  private void list(XSSFSheet sheet, int firstColumn, int lastColumn, String formula) {
    var helper = sheet.getDataValidationHelper();
    var validation =
        helper.createValidation(
            helper.createFormulaListConstraint(formula),
            new CellRangeAddressList(1, MAX_ROWS, firstColumn, lastColumn));
    validation.setShowErrorBox(true);
    // XSSF inverts this flag when writing the Excel dropdown setting.
    validation.setSuppressDropDownArrow(true);
    validation.createErrorBox("Opción inválida", "Elegí una opción de la lista.");
    sheet.addValidationData(validation);
  }

  private static DataImportException catalogTooLarge() {
    return DataImportException.invalid(
        "CATALOG_LIMIT", "El catálogo supera el tamaño de plantilla. Acotá por ciclo o trayecto.");
  }

  private static final class CatalogRanges {
    private final XSSFWorkbook book;
    private final XSSFSheet sheet;
    private int next = 1;

    CatalogRanges(XSSFWorkbook book, XSSFSheet sheet) {
      this.book = book;
      this.sheet = sheet;
      sheet.createRow(0).createCell(0);
      name("ImportEmpty", 1, 1);
    }

    String add(List<String> values) {
      if (values.isEmpty()) {
        return "ImportEmpty";
      }
      if (next + values.size() > MAX_CATALOG) {
        throw catalogTooLarge();
      }
      int first = next + 1;
      for (var value : values) {
        sheet.createRow(next++).createCell(0).setCellValue(value);
      }
      return name("ImportList" + first, first, next);
    }

    private String name(String label, int first, int last) {
      var range = book.createName();
      range.setNameName(label);
      range.setRefersToFormula(CATALOG + "!$A$" + first + ":$A$" + last);
      return label;
    }
  }

  public Input read(ImportType type, UUID institution, byte[] bytes) {
    checkPackage(bytes);
    try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
      if (!workbook
              .getPackagePart()
              .getContentType()
              .equals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml")
          || !workbook.getExternalLinksTable().isEmpty()) {
        throw invalidFile();
      }
      return readSheets(type, institution, workbook);
    } catch (DataImportException exception) {
      throw exception;
    } catch (RuntimeException | IOException exception) {
      throw invalidFile();
    }
  }

  private Input readSheets(ImportType type, UUID institution, XSSFWorkbook workbook) {
    var issues = new ArrayList<Issue>();
    var rows = new ArrayList<InputRow>();
    var sheet = workbook.getSheet(type.getSheet());
    var meta = workbook.getSheet(META);
    if (sheet == null || meta == null || meta.getRow(0) == null) {
      return structural(
          type, "MISSING_SHEET", "Falta la hoja de datos o de metadatos. Descargá la plantilla.");
    }
    var metadata = meta.getRow(0);
    var version = text(metadata.getCell(0));
    boolean current = Integer.toString(VERSION).equals(version);
    boolean usesDisplayLabels =
        type == ImportType.COURSE_ENROLLMENTS && (current || "2".equals(version));
    if ((!"1".equals(version) && !"2".equals(version) && !current)
        || !type.getPath().equals(text(metadata.getCell(1)))
        || !institution.toString().equals(text(metadata.getCell(2)))) {
      return structural(
          type,
          "TEMPLATE_MISMATCH",
          "La plantilla no corresponde a la institución, tipo o versión actual.");
    }

    var workbookLabels =
        usesDisplayLabels ? ImportWorkbookLabels.read(meta, MAX_CATALOG) : Map.<Choice, String>of();
    if (workbookLabels == null) {
      return structural(
          type,
          "INVALID_CATALOG",
          "El catálogo de la plantilla no es válido. Descargá una plantilla nueva.");
    }

    Set<String> allowed = Set.of(type.getSheet(), META, CATALOG, HELP);
    for (var other : workbook) {
      if (!allowed.contains(other.getSheetName())) {
        return structural(type, "UNEXPECTED_SHEET", "La planilla contiene una hoja desconocida.");
      }
    }

    var header = sheet.getRow(0);
    var columns = type.headersForVersion(version);
    if (header == null) {
      return structural(type, "INVALID_HEADER", "Faltan los encabezados de la plantilla.");
    }
    for (int index = 0; index < columns.size(); index++) {
      if (!columns.get(index).equals(text(header.getCell(index)))) {
        issues.add(
            new Issue(
                type.getSheet(),
                1,
                columns.get(index),
                "INVALID_HEADER",
                "Falta la columna en su posición original o el encabezado fue modificado."));
      }
    }
    for (var cell : header) {
      if (cell.getColumnIndex() >= columns.size() && hasValue(cell)) {
        issues.add(
            new Issue(
                type.getSheet(),
                1,
                "Encabezados",
                "UNEXPECTED_COLUMN",
                "Hay columnas adicionales."));
        break;
      }
    }
    if (!issues.isEmpty()) {
      return new Input(rows, issues);
    }

    for (var row : sheet) {
      if (row.getRowNum() == 0 || !hasValues(row)) {
        continue;
      }
      if (row.getRowNum() > MAX_ROWS) {
        return structural(
            type,
            "ROW_LIMIT",
            "Solo se admiten datos en las primeras 2.000 filas de la plantilla.");
      }
      int number = row.getRowNum() + 1;
      var values = new ArrayList<String>();
      for (int index = 0; index < columns.size(); index++) {
        var cell = row.getCell(index);
        var value = dataValue(type, cell, index);
        if (hasValue(cell) && (value == null || value.length() > 512)) {
          issues.add(
              new Issue(
                  type.getSheet(),
                  number,
                  columns.get(index),
                  "INVALID_CELL",
                  "Usá texto o una fecha válida. No se admiten fórmulas ni valores de más de 512 caracteres."));
          value = "";
        }
        values.add(value == null ? "" : value);
      }
      for (var cell : row) {
        if (cell.getColumnIndex() >= columns.size() && hasValue(cell)) {
          issues.add(
              new Issue(
                  type.getSheet(),
                  number,
                  "Columnas",
                  "UNEXPECTED_COLUMN",
                  "Hay datos fuera de las columnas de la plantilla."));
          break;
        }
      }
      var displayCells = List.copyOf(values);
      if (usesDisplayLabels) {
        resolveDisplayLabels(type, number, values, workbookLabels, issues, current);
      } else if (type == ImportType.COURSE_ENROLLMENTS) {
        displayCells = values.stream().map(ImportWorkbookLabels::display).toList();
      }
      rows.add(new InputRow(number, List.copyOf(values), displayCells));
    }
    return rows.isEmpty()
        ? structural(type, "EMPTY_FILE", "La planilla no tiene filas de datos.")
        : new Input(rows, issues);
  }

  private void resolveDisplayLabels(
      ImportType type,
      int row,
      List<String> values,
      Map<Choice, String> labels,
      List<Issue> issues,
      boolean withStudentSelector) {
    var course = values.get(1);
    var group = values.get(2);
    for (int column = withStudentSelector ? 0 : 1; column < ImportType.STATUS_COLUMN; column++) {
      var value = values.get(column);
      if (value.isEmpty()) {
        continue;
      }
      var choice =
          switch (column) {
            case 0 -> Choice.student(value);
            case 1 -> new Choice(course, "", "");
            case 2 -> new Choice(course, group, "");
            default -> new Choice(course, group, value);
          };
      var canonical = labels.get(choice);
      if (canonical == null
          || (column > 1 && course.isEmpty())
          || (column > 2 && group.isEmpty())) {
        issues.add(
            new Issue(
                type.getSheet(),
                row,
                type.getHeaders().get(column),
                "INVALID_SELECTION",
                "Elegí una opción de la plantilla que corresponda al curso y a la clase."));
        values.set(column, "");
      } else {
        values.set(column, canonical);
      }
    }
  }

  private boolean hasValues(Iterable<Cell> row) {
    for (var cell : row) {
      if (hasValue(cell)) {
        return true;
      }
    }
    return false;
  }

  private boolean hasValue(Cell cell) {
    return cell != null
        && cell.getCellType() != CellType.BLANK
        && (cell.getCellType() != CellType.STRING || !cell.getStringCellValue().isBlank());
  }

  private String dataValue(ImportType type, Cell cell, int column) {
    if (type == ImportType.COURSE_ENROLLMENTS
        && column > ImportType.FIRST_EVALUATION_COLUMN
        && (column - ImportType.FIRST_EVALUATION_COLUMN) % 2 == 1
        && cell != null
        && cell.getCellType() == CellType.NUMERIC
        && cell.getHyperlink() == null
        && !DateUtil.isCellDateFormatted(cell)
        && Double.isFinite(cell.getNumericCellValue())) {
      return java.math.BigDecimal.valueOf(cell.getNumericCellValue())
          .stripTrailingZeros()
          .toPlainString();
    }
    return text(cell);
  }

  private String text(Cell cell) {
    if (!hasValue(cell)) {
      return "";
    }
    if (cell.getHyperlink() != null) {
      return null;
    }
    if (cell.getCellType() == CellType.STRING) {
      return cell.getStringCellValue().strip();
    }
    if (cell.getCellType() == CellType.NUMERIC) {
      double number = cell.getNumericCellValue();
      if (cell.getColumnIndex() == 3
          && DateUtil.isCellDateFormatted(cell)
          && number == Math.rint(number)) {
        return cell.getLocalDateTimeCellValue().toLocalDate().toString();
      }
      if (cell.getColumnIndex() == 0
          && number >= 10_000_000
          && number <= 99_999_999
          && number == Math.rint(number)
          && !DateUtil.isCellDateFormatted(cell)) {
        return Long.toString((long) number);
      }
    }
    return null;
  }

  private Input structural(ImportType type, String code, String message) {
    return new Input(List.of(), List.of(new Issue(type.getSheet(), 1, "Planilla", code, message)));
  }

  private void checkPackage(byte[] bytes) {
    if (bytes.length > MAX_BYTES
        || bytes.length < 4
        || bytes[0] != 'P'
        || bytes[1] != 'K'
        || bytes[2] != 3
        || bytes[3] != 4) {
      throw invalidFile();
    }
    var xml = XMLInputFactory.newDefaultFactory();
    xml.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    xml.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    var names = new HashSet<String>();
    int expanded = 0;
    int cells = 0;
    try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
      for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
        var name = entry.getName();
        if (!names.add(name)
            || names.size() > 80
            || entry.isDirectory()
            || !(name.endsWith(".xml") || name.endsWith(".rels"))
            || name.contains("..")
            || name.startsWith("xl/externalLinks/")
            || name.startsWith("xl/embeddings/")) {
          throw invalidFile();
        }
        var contents = zip.readNBytes(MAX_EXPANDED - expanded + 1);
        expanded += contents.length;
        if (expanded > MAX_EXPANDED) {
          throw invalidFile();
        }
        cells = checkXml(xml, contents, cells);
      }
    } catch (IOException | XMLStreamException | IllegalArgumentException exception) {
      throw invalidFile();
    }
    if (!names.containsAll(Set.of("[Content_Types].xml", "xl/workbook.xml"))) {
      throw invalidFile();
    }
  }

  private int checkXml(XMLInputFactory factory, byte[] contents, int cells)
      throws XMLStreamException {
    var reader = factory.createXMLStreamReader(new ByteArrayInputStream(contents));
    try {
      int depth = 0;
      while (reader.hasNext()) {
        int event = reader.next();
        if (event == XMLStreamConstants.DTD || event == XMLStreamConstants.ENTITY_REFERENCE) {
          throw invalidFile();
        }
        if (event == XMLStreamConstants.START_ELEMENT) {
          String name = reader.getLocalName();
          if (++depth > 40
              || "c".equals(name) && ++cells > MAX_CELLS
              || "Relationship".equals(name)
                  && "External".equalsIgnoreCase(reader.getAttributeValue(null, "TargetMode"))) {
            throw invalidFile();
          }
        } else if (event == XMLStreamConstants.END_ELEMENT) {
          depth--;
        }
      }
      return cells;
    } finally {
      reader.close();
    }
  }

  private static DataImportException invalidFile() {
    return DataImportException.invalid(
        "INVALID_XLSX",
        "Subí una planilla .xlsx válida de hasta 5 MiB, sin macros ni vínculos externos.");
  }
}
