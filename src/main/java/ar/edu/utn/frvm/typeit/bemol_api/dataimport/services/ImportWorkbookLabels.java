package ar.edu.utn.frvm.typeit.bemol_api.dataimport.services;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.jspecify.annotations.Nullable;

final class ImportWorkbookLabels {
  private static final String UUID = "[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}";
  private static final Pattern REFERENCE =
      Pattern.compile(" \\[(" + UUID + ")(?:/" + UUID + ")?]$");
  private static final Pattern VARIANT = Pattern.compile(" \\([0-9]+\\)$");

  record Choice(String course, String group, String assignment) {
    static Choice student(String label) {
      return new Choice("", "", label);
    }

    String label() {
      if (!assignment.isEmpty()) {
        return assignment;
      }
      return group.isEmpty() ? course : group;
    }
  }

  static Map<String, String> displayLabels(Collection<String> canonical) {
    Set<String> reserved = new HashSet<>();
    canonical.forEach(value -> reserved.add(key(display(value))));
    Set<String> used = new HashSet<>();
    Map<String, String> result = new LinkedHashMap<>();
    for (var value : canonical) {
      String base = display(value);
      String label = base;
      int suffix = 2;
      while (!used.add(key(label))) {
        do {
          label = base + " (" + suffix++ + ")";
        } while (reserved.contains(key(label)));
      }
      result.put(label, value);
    }
    return result;
  }

  static void write(XSSFSheet sheet, Choice choice, String canonical) {
    var row = sheet.createRow(sheet.getLastRowNum() + 1);
    row.createCell(0).setCellValue(choice.course());
    row.createCell(1).setCellValue(choice.group());
    row.createCell(2).setCellValue(choice.assignment());
    row.createCell(3).setCellValue(canonical);
  }

  static @Nullable Map<Choice, String> read(XSSFSheet sheet, int limit) {
    if (sheet.getLastRowNum() > limit) {
      return null;
    }
    Map<Choice, String> result = new HashMap<>();
    for (var row : sheet) {
      if (row.getRowNum() == 0) {
        continue;
      }
      var course = text(row, 0);
      var group = text(row, 1);
      var assignment = text(row, 2);
      var canonical = text(row, 3);
      if (course == null
          || group == null
          || assignment == null
          || canonical == null
          || canonical.isEmpty()
          || course.isEmpty() && (!group.isEmpty() || assignment.isEmpty())
          || !course.isEmpty() && group.isEmpty() && !assignment.isEmpty()) {
        return null;
      }
      var choice = new Choice(course, group, assignment);
      var base = display(canonical);
      if ((!base.equals(choice.label())
              && !base.equals(VARIANT.matcher(choice.label()).replaceFirst("")))
          || result.putIfAbsent(choice, canonical) != null) {
        return null;
      }
    }
    return result;
  }

  private static @Nullable String text(Row row, int column) {
    var cell = row.getCell(column);
    if (cell == null || cell.getCellType() == CellType.BLANK) {
      return "";
    }
    if (cell.getCellType() != CellType.STRING || cell.getStringCellValue().length() > 512) {
      return null;
    }
    return cell.getStringCellValue();
  }

  static String display(String value) {
    return REFERENCE.matcher(value).replaceFirst("");
  }

  private static String key(String value) {
    return value.toLowerCase(Locale.ROOT);
  }
}
