package com.pms.system.goalsheet.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;

@Service
public class GoalSheetExportService {

	private static final String[] HEADERS = {
			"Objectives", "Measures", "Target", "Weightage", "Actual", "Rating", "Score",
			"Rating Guideline", "Rationale Details", "Remarks"
	};
	private static final short NAVY = IndexedColors.DARK_BLUE.getIndex();
	private static final short GREEN = IndexedColors.GREEN.getIndex();
	private static final short WHITE = IndexedColors.WHITE.getIndex();

	public byte[] createExcel(GoalSheetDTO goalSheet, boolean includeAssignedAppraiser) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			Sheet sheet = workbook.createSheet("Goal Sheet");
			sheet.setDisplayGridlines(false);
			sheet.setAutobreaks(true);
			sheet.getPrintSetup().setLandscape(true);
			sheet.getPrintSetup().setFitWidth((short) 1);
			sheet.getPrintSetup().setFitHeight((short) 0);
			sheet.setFitToPage(true);
			sheet.setMargin(Sheet.LeftMargin, 0.2);
			sheet.setMargin(Sheet.RightMargin, 0.2);

			CellStyle titleStyle = cellStyle(workbook, WHITE, NAVY, true, 13,
					HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
			CellStyle metaLabelStyle = cellStyle(workbook, NAVY, WHITE, true, 9,
					HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
			CellStyle metaValueStyle = cellStyle(workbook, NAVY, WHITE, false, 9,
					HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
			CellStyle[] headerStyles = new CellStyle[HEADERS.length];
			for (int column = 0; column < HEADERS.length; column++) {
				headerStyles[column] = cellStyle(workbook, WHITE,
						column >= 4 && column <= 6 || column == 9 ? GREEN : NAVY,
						true, 9, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
			}
			CellStyle textStyle = cellStyle(workbook, IndexedColors.BLACK.getIndex(), WHITE, false, 9,
					HorizontalAlignment.LEFT, VerticalAlignment.TOP);
			textStyle.setWrapText(true);
			CellStyle centerStyle = cellStyle(workbook, IndexedColors.BLACK.getIndex(), WHITE, false, 9,
					HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
			centerStyle.setWrapText(true);
			CellStyle percentageStyle = workbook.createCellStyle();
			percentageStyle.cloneStyleFrom(centerStyle);
			percentageStyle.setDataFormat(workbook.createDataFormat().getFormat("0.##\"%\""));
			CellStyle totalLabelStyle = cellStyle(workbook, IndexedColors.BLACK.getIndex(), WHITE, true, 9,
					HorizontalAlignment.LEFT, VerticalAlignment.CENTER);
			CellStyle totalValueStyle = cellStyle(workbook, GREEN, WHITE, true, 9,
					HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
			CellStyle signatureStyle = cellStyle(workbook, IndexedColors.BLACK.getIndex(), WHITE, false, 9,
					HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
			signatureStyle.setWrapText(true);

			int titleRowIndex = 0;
			Row titleRow = sheet.createRow(titleRowIndex++);
			titleRow.setHeightInPoints(38);
			mergeAndSet(sheet, titleRow, 0, 0, "", titleStyle);
			mergeAndSet(sheet, titleRow, 1, 7, scorecardTitle(goalSheet), titleStyle);
			mergeAndSet(sheet, titleRow, 8, 9, "Version No: 1.0", metaLabelStyle);

			Row dateRow = sheet.createRow(titleRowIndex++);
			dateRow.setHeightInPoints(21);
			mergeAndSet(sheet, dateRow, 0, 3, "", metaValueStyle);
			mergeAndSet(sheet, dateRow, 4, 5, "Date: " + LocalDate.now(), metaLabelStyle);
			mergeAndSet(sheet, dateRow, 6, 7, "Assessment Date:", metaLabelStyle);
			mergeAndSet(sheet, dateRow, 8, 9, blank(goalSheet.getApprovedAt()), metaValueStyle);
			addExcelLogo(workbook, sheet);

			Row headerRow = sheet.createRow(titleRowIndex++);
			headerRow.setHeightInPoints(28);
			for (int column = 0; column < HEADERS.length; column++) {
				Cell cell = headerRow.createCell(column);
				cell.setCellValue(HEADERS[column]);
				cell.setCellStyle(headerStyles[column]);
			}

			List<GoalDTO> goals = goalSheet.getGoals() == null ? List.of() : goalSheet.getGoals();
			for (GoalDTO goal : goals) {
				Row row = sheet.createRow(titleRowIndex++);
				List<Object> values = goalValues(goal);
				row.setHeightInPoints(goalRowHeight(values));
				for (int column = 0; column < HEADERS.length; column++) {
					Cell cell = row.createCell(column);
					writeCell(cell, values.get(column));
					cell.setCellStyle(column == 3 || column == 4
							? percentageStyle : (column == 0 ? textStyle : column == 1 || column == 7
									|| column == 8 || column == 9 ? textStyle : centerStyle));
				}
			}

			int totalRowIndex = Math.max(titleRowIndex, 8);
			Row totalRow = sheet.createRow(totalRowIndex++);
			totalRow.setHeightInPoints(20);
			mergeAndSet(sheet, totalRow, 0, 2, "TOTAL", totalLabelStyle);
			Cell weightTotal = totalRow.createCell(3);
			Double totalWeightage = totalWeightage(goalSheet, goals);
			if (totalWeightage == null) {
				weightTotal.setCellValue("");
			} else {
				weightTotal.setCellValue(totalWeightage);
			}
			weightTotal.setCellStyle(totalValueStyle);
			for (int column = 4; column < HEADERS.length; column++) {
				Cell cell = totalRow.createCell(column);
				cell.setCellValue("");
				cell.setCellStyle(totalLabelStyle);
			}

			Row signaturesTop = sheet.createRow(totalRowIndex + 1);
			signaturesTop.setHeightInPoints(24);
			mergeAndSet(sheet, signaturesTop, 0, 4, "Scorecard owned by:", signatureStyle);
			mergeAndSet(sheet, signaturesTop, 5, 9, "Approved by:", signatureStyle);
			Row signaturesName = sheet.createRow(totalRowIndex + 2);
			signaturesName.setHeightInPoints(38);
			mergeAndSet(sheet, signaturesName, 0, 4,
					"Name of employee\n" + blank(goalSheet.getEmployeeName()) + "\n("
							+ blank(goalSheet.getEmployeeDesignation()) + ")",
					signatureStyle);
			mergeAndSet(sheet, signaturesName, 5, 9,
					"Name of supervisor\n" + blank(goalSheet.getSupervisorName()) + "\n("
							+ blank(goalSheet.getSupervisorDesignation()) + ")",
					signatureStyle);
			Row signatureLine = sheet.createRow(totalRowIndex + 3);
			signatureLine.setHeightInPoints(25);
			mergeAndSet(sheet, signatureLine, 0, 4, "Signature: ______________________________", signatureStyle);
			mergeAndSet(sheet, signatureLine, 5, 9, "Signature: ______________________________", signatureStyle);

			int[] widths = { 28, 24, 21, 12, 12, 12, 12, 31, 34, 26 };
			for (int column = 0; column < widths.length; column++) {
				sheet.setColumnWidth(column, widths[column] * 256);
			}
			workbook.write(output);
			return output.toByteArray();
		}
	}

	public byte[] createPdf(GoalSheetDTO goalSheet, boolean includeAssignedAppraiser)
			throws IOException, DocumentException {
		try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			Document document = new Document(PageSize.A3.rotate(), 18, 18, 18, 18);
			PdfWriter.getInstance(document, output);
			document.open();
			PdfPTable header = new PdfPTable(new float[] { 1.35f, 7.5f, 2.1f });
			header.setWidthPercentage(100);
			header.setWidths(new float[] { 1.35f, 7.5f, 2.1f });
			header.addCell(pdfLogoCell());
			PdfPCell titleCell = new PdfPCell(new Phrase(scorecardTitle(goalSheet),
					FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, NAVY)));
			titleCell.setHorizontalAlignment(PdfPCell.ALIGN_CENTER);
			titleCell.setVerticalAlignment(PdfPCell.ALIGN_MIDDLE);
			titleCell.setRowspan(2);
			header.addCell(titleCell);
			header.addCell(pdfCell("Version No: 1.0", true, NAVY, WHITE));
			header.addCell(pdfCell("Date: " + LocalDate.now() + "\nAssessment Date: "
					+ blank(goalSheet.getApprovedAt()), true, NAVY, WHITE));
			document.add(header);

			PdfPTable table = new PdfPTable(HEADERS.length);
			table.setWidthPercentage(100);
			table.setWidths(new float[] { 2.4f, 2.1f, 1.8f, 1.0f, 1.0f, 0.9f, 0.9f, 2.6f, 2.8f, 2.1f });
			table.setHeaderRows(1);
			for (int column = 0; column < HEADERS.length; column++) {
				table.addCell(pdfHeaderCell(HEADERS[column],
						column >= 4 && column <= 6 || column == 9 ? GREEN : NAVY));
			}
			List<GoalDTO> goals = goalSheet.getGoals() == null ? List.of() : goalSheet.getGoals();
			for (GoalDTO goal : goals) {
				List<Object> values = goalValues(goal);
				for (int column = 0; column < HEADERS.length; column++) {
					table.addCell(pdfBodyCell(formatColumnValue(column, values.get(column))));
				}
			}
			PdfPCell totalLabel = new PdfPCell(new Phrase("TOTAL",
					FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8)));
			totalLabel.setColspan(3);
			totalLabel.setBorder(Rectangle.BOX);
			totalLabel.setPadding(5);
			table.addCell(totalLabel);
			Double total = totalWeightage(goalSheet, goals);
			PdfPCell totalWeight = new PdfPCell(new Phrase(total == null ? "" : percentage(total),
					FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8)));
			totalWeight.setBackgroundColor(new java.awt.Color(0, 166, 81));
			totalWeight.setHorizontalAlignment(PdfPCell.ALIGN_CENTER);
			totalWeight.setPadding(5);
			table.addCell(totalWeight);
			for (int column = 4; column < HEADERS.length; column++) {
				table.addCell(pdfBodyCell(""));
			}
			document.add(table);

			document.add(new Paragraph(" "));
			PdfPTable approvals = new PdfPTable(2);
			approvals.setWidthPercentage(100);
			approvals.setWidths(new float[] { 1, 1 });
			approvals.addCell(signatureCell("Scorecard owned by:\n\n\nName of employee\n"
					+ blank(goalSheet.getEmployeeName()) + "\n(" + blank(goalSheet.getEmployeeDesignation())
					+ ")\n\nSignature: ______________________________"));
			approvals.addCell(signatureCell("Approved by:\n\n\nName of supervisor\n"
					+ blank(goalSheet.getSupervisorName()) + "\n(" + blank(goalSheet.getSupervisorDesignation())
					+ ")\n\nSignature: ______________________________"));
			document.add(approvals);
			document.close();
			return output.toByteArray();
		}
	}

	private static List<Object> goalValues(GoalDTO goal) {
		return List.of(
				blank(goal.getGoalTitle()),
				blank(goal.getMeasures()),
				blank(goal.getTarget()),
				goal.getWeightage() == null ? "" : goal.getWeightage(),
				goal.getProgressPercentage() == null ? "" : goal.getProgressPercentage(),
				ratingValue(goal.getRatingDone()),
				goal.getWeightedScore() == null ? "" : goal.getWeightedScore(),
				ratingGuideline(goal),
				rationaleDetails(goal),
				blank(goal.getRemarks()));
	}

	private static String ratingGuideline(GoalDTO goal) {
		List<String> levels = new ArrayList<>();
		addGuideline(levels, 1, goal.getRating1Description());
		addGuideline(levels, 2, goal.getRating2Description());
		addGuideline(levels, 3, goal.getRating3Description());
		addGuideline(levels, 4, goal.getRating4Description());
		addGuideline(levels, 5, goal.getRating5Description());
		if (levels.isEmpty()) {
			return blank(goal.getRatingGuideline());
		}
		return String.join("\n", levels);
	}

	private static void addGuideline(List<String> levels, int rating, String description) {
		if (description != null && !description.isBlank()) {
			levels.add(rating + " - " + description.trim());
		}
	}

	private static String rationaleDetails(GoalDTO goal) {
		List<String> details = new ArrayList<>();
		if (goal.getSelfRatingDone() != null && !goal.getSelfRatingDone().isBlank()) {
			details.add("Self-rating: " + goal.getSelfRatingDone());
		}
		addDetail(details, "Self-feedback", goal.getSelfFeedback());
		addDetail(details, "Employee comment", goal.getEmployeeReviewComments());
		addDetail(details, "Employee comments", goal.getEmployeeComments());
		addDetail(details, "Supervisor comments", goal.getSupervisorComments());
		return String.join("\n", details);
	}

	private static void addDetail(List<String> details, String label, Object value) {
		if (value != null && !value.toString().isBlank()) {
			details.add(label + ": " + value);
		}
	}

	private static Object ratingValue(String rating) {
		if (rating == null || rating.isBlank()) {
			return "";
		}
		int separator = rating.indexOf(" - ");
		return separator > 0 ? rating.substring(0, separator).trim() : rating.trim();
	}

	private static String formatColumnValue(int column, Object value) {
		if ((column == 3 || column == 4) && value instanceof Number number) {
			return percentage(number);
		}
		return value(value);
	}

	private static Double totalWeightage(GoalSheetDTO goalSheet, List<GoalDTO> goals) {
		if (goalSheet.getTotalWeightage() != null) {
			return goalSheet.getTotalWeightage();
		}
		if (goals.isEmpty() || goals.stream().anyMatch(goal -> goal.getWeightage() == null)) {
			return null;
		}
		return goals.stream().mapToDouble(GoalDTO::getWeightage).sum();
	}

	private static String scorecardTitle(GoalSheetDTO goalSheet) {
		String designation = blank(goalSheet.getEmployeeDesignation());
		String year = goalSheet.getPerformanceYear() == null
				? blank(goalSheet.getPerformanceCycleName()) : goalSheet.getPerformanceYear().toString();
		return "Goal Sheet of " + designation + " for the Financial year " + year;
	}

	private static float goalRowHeight(List<Object> values) {
		int[] columnWidths = { 28, 24, 21, 12, 12, 12, 12, 31, 34, 26 };
		int maximumLines = 1;
		for (int column = 0; column < values.size(); column++) {
			maximumLines = Math.max(maximumLines, wrappedLineCount(blank(values.get(column)), columnWidths[column]));
		}
		return Math.max(48, maximumLines * 12 + 10);
	}

	private static int wrappedLineCount(String value, int width) {
		int lines = 0;
		for (String explicitLine : value.split("\\R", -1)) {
			lines += Math.max(1, (explicitLine.length() + width - 1) / width);
		}
		return lines;
	}

	private static CellStyle cellStyle(Workbook workbook, short fontColor, short fillColor, boolean bold, int size,
			HorizontalAlignment alignment, VerticalAlignment verticalAlignment) {
		CellStyle style = workbook.createCellStyle();
		Font font = workbook.createFont();
		font.setBold(bold);
		font.setFontHeightInPoints((short) size);
		font.setColor(fontColor);
		style.setFont(font);
		style.setFillForegroundColor(fillColor);
		style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
		style.setAlignment(alignment);
		style.setVerticalAlignment(verticalAlignment);
		style.setBorderTop(BorderStyle.THIN);
		style.setBorderBottom(BorderStyle.THIN);
		style.setBorderLeft(BorderStyle.THIN);
		style.setBorderRight(BorderStyle.THIN);
		return style;
	}

	private static void mergeAndSet(Sheet sheet, Row row, int firstColumn, int lastColumn,
			String value, CellStyle style) {
		if (firstColumn != lastColumn) {
			sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(
					row.getRowNum(), row.getRowNum(), firstColumn, lastColumn));
		}
		Cell cell = row.createCell(firstColumn);
		cell.setCellValue(value);
		cell.setCellStyle(style);
		for (int column = firstColumn + 1; column <= lastColumn; column++) {
			Cell mergedCell = row.createCell(column);
			mergedCell.setCellStyle(style);
		}
	}

	private static void writeCell(Cell cell, Object value) {
		if (value instanceof Number number) {
			cell.setCellValue(number.doubleValue());
		} else {
			cell.setCellValue(blank(value));
		}
	}

	private static void addExcelLogo(XSSFWorkbook workbook, Sheet sheet) throws IOException {
		ClassPathResource resource = new ClassPathResource("static/images/bnblogo.png");
		try (InputStream input = resource.getInputStream()) {
			int pictureIndex = workbook.addPicture(IOUtils.toByteArray(input), Workbook.PICTURE_TYPE_PNG);
			CreationHelper helper = workbook.getCreationHelper();
			ClientAnchor anchor = helper.createClientAnchor();
			anchor.setCol1(0);
			anchor.setRow1(0);
			anchor.setCol2(1);
			anchor.setRow2(2);
			sheet.createDrawingPatriarch().createPicture(anchor, pictureIndex).resize(0.95);
		}
	}

	private static PdfPCell pdfLogoCell() throws IOException, DocumentException {
		ClassPathResource resource = new ClassPathResource("static/images/bnblogo.png");
		try (InputStream input = resource.getInputStream()) {
			Image logo = Image.getInstance(IOUtils.toByteArray(input));
			logo.scaleToFit(105, 42);
			PdfPCell cell = new PdfPCell(logo, true);
			cell.setRowspan(2);
			cell.setHorizontalAlignment(PdfPCell.ALIGN_CENTER);
			cell.setVerticalAlignment(PdfPCell.ALIGN_MIDDLE);
			return cell;
		}
	}

	private static PdfPCell pdfHeaderCell(String text, short color) {
		PdfPCell cell = new PdfPCell(new Phrase(text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8,
				java.awt.Color.WHITE)));
		cell.setBackgroundColor(color == GREEN ? new java.awt.Color(0, 166, 81) : new java.awt.Color(37, 45, 96));
		cell.setHorizontalAlignment(PdfPCell.ALIGN_CENTER);
		cell.setVerticalAlignment(PdfPCell.ALIGN_MIDDLE);
		cell.setPadding(6);
		cell.setMinimumHeight(28);
		return cell;
	}

	private static PdfPCell pdfCell(String text, boolean bold, short background, short foreground) {
		int style = bold ? com.lowagie.text.Font.BOLD : com.lowagie.text.Font.NORMAL;
		java.awt.Color fontColor = foreground == WHITE ? java.awt.Color.WHITE : java.awt.Color.BLACK;
		PdfPCell cell = new PdfPCell(new Phrase(text,
				FontFactory.getFont(FontFactory.HELVETICA, 9, style, fontColor)));
		cell.setBackgroundColor(background == NAVY ? new java.awt.Color(37, 45, 96) : java.awt.Color.WHITE);
		cell.setHorizontalAlignment(PdfPCell.ALIGN_CENTER);
		cell.setVerticalAlignment(PdfPCell.ALIGN_MIDDLE);
		cell.setPadding(5);
		cell.setMinimumHeight(22);
		return cell;
	}

	private static PdfPCell pdfBodyCell(String text) {
		PdfPCell cell = new PdfPCell(new Phrase(text,
				FontFactory.getFont(FontFactory.HELVETICA, 7, java.awt.Color.BLACK)));
		cell.setVerticalAlignment(PdfPCell.ALIGN_TOP);
		cell.setPadding(5);
		cell.setMinimumHeight(48);
		return cell;
	}

	private static PdfPCell signatureCell(String text) {
		PdfPCell cell = new PdfPCell(new Phrase(text,
				FontFactory.getFont(FontFactory.HELVETICA, 9, java.awt.Color.BLACK)));
		cell.setHorizontalAlignment(PdfPCell.ALIGN_CENTER);
		cell.setVerticalAlignment(PdfPCell.ALIGN_MIDDLE);
		cell.setMinimumHeight(120);
		cell.setPadding(10);
		return cell;
	}

	private static String percentage(Number value) {
		return value == null ? "" : value + "%";
	}

	private static String value(Object value) {
		return value == null || value.toString().isBlank() ? "-" : value.toString();
	}

	private static String blank(Object value) {
		return value == null ? "" : value.toString();
	}
}
