package ar.edu.utn.frvm.typeit.bemol_api.common.export;

import static ar.edu.utn.frvm.typeit.bemol_api.common.time.BusinessDateProvider.BUSINESS_ZONE;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class ReportWorkbookWriter {
  public static final int MAX_ROWS = SpreadsheetVersion.EXCEL2007.getMaxRows() - 1;

  public ReportExport.Workbook write(
      final ReportExport report, final Consumer<Consumer<List<Object>>> readRows) {
    return write(report, List.of(), readRows);
  }

  public ReportExport.Workbook write(
      final ReportExport report,
      final List<Integer> widths,
      final Consumer<Consumer<List<Object>>> readRows) {
    try (final var workbook = new SXSSFWorkbook(100);
        final var output = new ByteArrayOutputStream()) {
      workbook.setCompressTempFiles(true);
      final var centered = workbook.createCellStyle();
      centered.setVerticalAlignment(VerticalAlignment.CENTER);
      final var date = workbook.createCellStyle();
      date.cloneStyleFrom(centered);
      final var dateTime = workbook.createCellStyle();
      dateTime.cloneStyleFrom(centered);
      final var formats = workbook.createDataFormat();
      date.setDataFormat(formats.getFormat("dd/mm/yyyy"));
      dateTime.setDataFormat(formats.getFormat("dd/mm/yyyy hh:mm:ss"));
      final var bold = workbook.createFont();
      bold.setBold(true);
      final var heading = workbook.createCellStyle();
      heading.cloneStyleFrom(centered);
      heading.setFont(bold);
      final var text = workbook.createCellStyle();
      text.cloneStyleFrom(centered);
      text.setWrapText(true);

      final var styles = new Styles(heading, text, date, dateTime, centered);
      writeMetadata(workbook, report, styles);
      final var sheet = workbook.createSheet("Resultados");
      sheet.createFreezePane(0, 1);
      final var headers = sheet.createRow(0);
      final var columnWidths = new ArrayList<Integer>(report.columns().size());
      for (int index = 0; index < report.columns().size(); index++) {
        final var label = report.columns().get(index);
        final var cell = headers.createCell(index);
        cell.setCellValue(label);
        cell.setCellStyle(heading);
        final int minimum = widths.isEmpty() ? defaultWidth(label) : widths.get(index);
        final int width = Math.max(minimum, label.length() + 4);
        columnWidths.add(width);
        sheet.setColumnWidth(index, width * 256);
      }

      readRows.accept(
          values -> {
            final var row = sheet.createRow(sheet.getLastRowNum() + 1);
            writeRow(row, values, styles);
            row.setHeightInPoints(rowHeight(values, columnWidths));
          });
      workbook.write(output);
      return new ReportExport.Workbook(report.fileName() + ".xlsx", output.toByteArray());
    } catch (final IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  private void writeMetadata(
      final SXSSFWorkbook workbook, final ReportExport report, final Styles styles) {
    final var sheet = workbook.createSheet("Consulta");
    sheet.setColumnWidth(0, 26 * 256);
    sheet.setColumnWidth(1, 64 * 256);
    final var title = sheet.createRow(0).createCell(0);
    title.setCellValue(report.title());
    title.setCellStyle(styles.heading());
    final var cutoff = sheet.createRow(1);
    setValue(cutoff.createCell(0), "Fecha de corte", styles);
    setValue(cutoff.createCell(1), businessTime(report.cutoffUtc()), styles);
    final var total = sheet.createRow(2);
    setValue(total.createCell(0), "Filas", styles);
    setValue(total.createCell(1), report.totalRows(), styles);

    report
        .filters()
        .forEach(
            (label, value) -> {
              final var row = sheet.createRow(sheet.getLastRowNum() + 1);
              setValue(row.createCell(0), label, styles);
              setValue(row.createCell(1), value, styles);
            });
  }

  private static LocalDateTime businessTime(final LocalDateTime utc) {
    return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(BUSINESS_ZONE).toLocalDateTime();
  }

  private void writeRow(final Row row, final List<Object> values, final Styles styles) {
    for (int index = 0; index < values.size(); index++) {
      setValue(row.createCell(index), values.get(index), styles);
    }
  }

  private int defaultWidth(final String label) {
    return switch (label) {
      case "Curso", "Horarios", "Cupos vacantes" -> 35;
      case "Clase" -> 10;
      default -> 22;
    };
  }

  private float rowHeight(final List<Object> values, final List<Integer> widths) {
    int lines = 1;
    for (int index = 0; index < values.size(); index++) {
      final int width = widths.get(index) - 2;
      final int wrapped =
          values
              .get(index)
              .toString()
              .lines()
              .mapToInt(line -> Math.max(1, (line.length() + width - 1) / width))
              .sum();
      lines = Math.max(lines, wrapped);
    }
    return Math.min(408, 16 * lines + 2);
  }

  private void setValue(final Cell cell, final Object value, final Styles styles) {
    switch (value) {
      case LocalDate day -> {
        cell.setCellValue(day);
        cell.setCellStyle(styles.date());
      }
      case LocalDateTime instant -> {
        cell.setCellValue(instant);
        cell.setCellStyle(styles.dateTime());
      }
      case Number number -> {
        cell.setCellValue(number.doubleValue());
        cell.setCellStyle(styles.centered());
      }
      default -> {
        cell.setCellValue(value.toString());
        cell.setCellStyle(styles.text());
      }
    }
  }

  private record Styles(
      CellStyle heading, CellStyle text, CellStyle date, CellStyle dateTime, CellStyle centered) {}
}
