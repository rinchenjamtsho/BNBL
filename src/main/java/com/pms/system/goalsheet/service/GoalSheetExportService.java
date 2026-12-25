package com.pms.system.goalsheet.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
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
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation;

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
import com.pms.system.goalsheet.GoalAppraiserEligibility;
import com.pms.system.goalsheet.GoalSheetFinancialYear;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;

@Service
public class GoalSheetExportService {

	private static final String[] REGULAR_HEADERS = {
			"Objectives", "Measures", "Target", "Baseline / Calculation / Evidence",
			"Weightage", "Actual", "Rating", "Score",
			"Rating Guideline", "Rationale", "Rationale Details", "Remarks"
	};
	private static final String[] CORPORATE_HEADERS = {
			"Objectives", "Measures", "Target", "Baseline / Calculation / Evidence",
			"Weightage", "Actual", "Rating", "Score", "Rating Guideline",
			"Rationale", "Remarks"
	};
	private static final short NAVY = IndexedColors.DARK_BLUE.getIndex();
	private static final short GREEN = IndexedColors.GREEN.getIndex();
	private static final short WHITE = IndexedColors.WHITE.getIndex();

	public byte[] createExcel(GoalSheetDTO goalSheet, boolean includeAssignedAppraiser) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			boolean corporate = isCorporateScorecard(goalSheet);
			boolean includeAssignedColumn = includeAssignedAppraiser && requiresAssignedAppraiser(goalSheet);
			String[] headers = headers(goalSheet, includeAssignedColumn);
			int lastColumn = headers.length - 1;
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
			CellStyle[] headerStyles = new CellStyle[headers.length];
			for (int column = 0; column < headers.length; column++) {
				headerStyles[column] = cellStyle(workbook, WHITE,
						(corporate ? column == 7 || column == 10
								: column >= 5 && column <= 7 || column == 10)
								? GREEN : NAVY,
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
			mergeAndSet(sheet, titleRow, 1, Math.min(7, lastColumn - 2), scorecardTitle(goalSheet), titleStyle);
			mergeAndSet(sheet, titleRow, lastColumn - 1, lastColumn, "Version No: 1.0", metaLabelStyle);

			Row dateRow = sheet.createRow(titleRowIndex++);
			dateRow.setHeightInPoints(21);
			mergeAndSet(sheet, dateRow, 0, Math.max(0, lastColumn - 6), "", metaValueStyle);
			mergeAndSet(sheet, dateRow, Math.max(1, lastColumn - 5), Math.max(2, lastColumn - 4),
					"Date: " + LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE), metaLabelStyle);
			mergeAndSet(sheet, dateRow, Math.max(3, lastColumn - 3), Math.max(4, lastColumn - 2),
					"Assessment Date:", metaLabelStyle);
			mergeAndSet(sheet, dateRow, lastColumn - 1, lastColumn, goalSheet.getApprovedAtDate(), metaValueStyle);
			addExcelLogo(workbook, sheet);

			Row headerRow = sheet.createRow(titleRowIndex++);
			headerRow.setHeightInPoints(28);
			for (int column = 0; column < headers.length; column++) {
				Cell cell = headerRow.createCell(column);
				cell.setCellValue(headers[column]);
				cell.setCellStyle(headerStyles[column]);
			}

			List<GoalDTO> goals = goalSheet.getGoals() == null ? List.of() : goalSheet.getGoals();
			for (GoalDTO goal : goals) {
				Row row = sheet.createRow(titleRowIndex++);
				List<Object> values = goalValues(goalSheet, goal, includeAssignedColumn);
				row.setHeightInPoints(goalRowHeight(values, corporate));
				for (int column = 0; column < headers.length; column++) {
					Cell cell = row.createCell(column);
					writeCell(cell, values.get(column));
					boolean textColumn = column == 0 || column == 1 || column == 2 || column == 3 || column >= 8;
					cell.setCellStyle(!corporate && (column == 4 || column == 5)
							? percentageStyle : textColumn ? textStyle : centerStyle);
				}
			}

			int totalRowIndex = Math.max(titleRowIndex, 8);
			Row totalRow = sheet.createRow(totalRowIndex++);
			totalRow.setHeightInPoints(20);
			mergeAndSet(sheet, totalRow, 0, 2, "TOTAL", totalLabelStyle);
			Cell weightTotal = totalRow.createCell(4);
			Double totalWeightage = totalWeightage(goalSheet, goals);
			if (totalWeightage == null) {
				weightTotal.setCellValue("");
			} else {
				weightTotal.setCellValue(totalWeightage);
			}
			weightTotal.setCellStyle(totalValueStyle);
			Cell scoreTotal = totalRow.createCell(7);
			BigDecimal score = totalWeightedScore(goals);
			scoreTotal.setCellValue(score.doubleValue());
			scoreTotal.setCellStyle(totalValueStyle);
			for (int column = 5; column < headers.length; column++) {
				if (column == 7) {
					continue;
				}
				Cell cell = totalRow.createCell(column);
				cell.setCellValue("");
				cell.setCellStyle(totalLabelStyle);
			}

			Row signaturesTop = sheet.createRow(totalRowIndex + 1);
			signaturesTop.setHeightInPoints(24);
			int split = (lastColumn + 1) / 2 - 1;
			mergeAndSet(sheet, signaturesTop, 0, split, "Scorecard owned by:", signatureStyle);
			mergeAndSet(sheet, signaturesTop, split + 1, lastColumn, "Approved by:", signatureStyle);
			Row signaturesName = sheet.createRow(totalRowIndex + 2);
			signaturesName.setHeightInPoints(50);
			mergeAndSet(sheet, signaturesName, 0, split,
					"Name of employee\n" + blank(goalSheet.getEmployeeName()) + "\n("
							+ blank(goalSheet.getEmployeeDesignation()) + ")",
					signatureStyle);
			mergeAndSet(sheet, signaturesName, split + 1, lastColumn,
					approvalPersonLabel(goalSheet) + "\n" + blank(approvalPersonName(goalSheet)) + "\n("
							+ blank(approvalPersonDesignation(goalSheet)) + ")\nDepartment: "
							+ blank(approvalPersonDepartment(goalSheet)),
					signatureStyle);
			Row signatureLine = sheet.createRow(totalRowIndex + 3);
			signatureLine.setHeightInPoints(25);
			mergeAndSet(sheet, signatureLine, 0, split, "Signature: ______________________________", signatureStyle);
			mergeAndSet(sheet, signatureLine, split + 1, lastColumn, "Signature: ______________________________", signatureStyle);

			int[] widths = corporate ? new int[] { 28, 24, 21, 30, 12, 12, 12, 12, 31, 32, 26 }
					: new int[] { 28, 24, 21, 30, 12, 12, 12, 12, 31, 24, 34, 26 };
			if (includeAssignedColumn) {
				widths = java.util.Arrays.copyOf(widths, widths.length + 1);
				widths[widths.length - 1] = 24;
			}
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
			boolean corporate = isCorporateScorecard(goalSheet);
			boolean includeAssignedColumn = includeAssignedAppraiser && requiresAssignedAppraiser(goalSheet);
			String[] headers = headers(goalSheet, includeAssignedColumn);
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
			header.addCell(pdfCell("Date: " + LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE) + "\nAssessment Date: "
					+ goalSheet.getApprovedAtDate(), true, NAVY, WHITE));
			document.add(header);

			PdfPTable table = new PdfPTable(headers.length);
			table.setWidthPercentage(100);
			float[] columnWidths = corporate
					? new float[] { 2.4f, 2.1f, 1.8f, 2.4f, 1.0f, 1.0f, 1.0f, 1.0f, 2.6f, 2.8f, 2.1f }
					: new float[] { 2.4f, 2.1f, 1.8f, 2.4f, 1.0f, 0.9f, 0.9f, 0.9f, 2.6f, 2.4f, 2.8f, 2.1f };
			if (includeAssignedColumn) {
				columnWidths = java.util.Arrays.copyOf(columnWidths, columnWidths.length + 1);
				columnWidths[columnWidths.length - 1] = 2.0f;
			}
			table.setWidths(columnWidths);
			table.setHeaderRows(1);
			for (int column = 0; column < headers.length; column++) {
				table.addCell(pdfHeaderCell(headers[column],
						(corporate ? column == 7 || column == 10
								: column >= 5 && column <= 7 || column == 10) ? GREEN : NAVY));
			}
			List<GoalDTO> goals = goalSheet.getGoals() == null ? List.of() : goalSheet.getGoals();
			for (GoalDTO goal : goals) {
				List<Object> values = goalValues(goalSheet, goal, includeAssignedColumn);
				for (int column = 0; column < headers.length; column++) {
					table.addCell(pdfBodyCell(formatColumnValue(goalSheet, column, values.get(column))));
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
			for (int column = 5; column < headers.length; column++) {
				if (column == 7) {
					PdfPCell scoreTotal = new PdfPCell(new Phrase(totalWeightedScore(goals).stripTrailingZeros().toPlainString(),
							FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8)));
					scoreTotal.setBackgroundColor(new java.awt.Color(0, 166, 81));
					scoreTotal.setHorizontalAlignment(PdfPCell.ALIGN_CENTER);
					scoreTotal.setPadding(5);
					table.addCell(scoreTotal);
					continue;
				}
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
			approvals.addCell(signatureCell("Approved by:\n\n\n" + approvalPersonLabel(goalSheet) + "\n"
					+ blank(approvalPersonName(goalSheet)) + "\n("
					+ blank(approvalPersonDesignation(goalSheet)) + ")\nDepartment: "
					+ blank(approvalPersonDepartment(goalSheet))
					+ "\n\nSignature: ______________________________"));
			document.add(approvals);
			document.close();
			return output.toByteArray();
		}
	}

	public byte[] createWord(GoalSheetDTO goalSheet, boolean includeAssignedAppraiser) throws IOException {
		try (XWPFDocument document = new XWPFDocument();
				ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			CTSectPr section = document.getDocument().getBody().isSetSectPr()
					? document.getDocument().getBody().getSectPr()
					: document.getDocument().getBody().addNewSectPr();
			CTPageSz pageSize = section.isSetPgSz() ? section.getPgSz() : section.addNewPgSz();
			pageSize.setOrient(STPageOrientation.LANDSCAPE);
			pageSize.setW(BigInteger.valueOf(16838));
			pageSize.setH(BigInteger.valueOf(11906));

			XWPFParagraph title = document.createParagraph();
			title.setAlignment(ParagraphAlignment.CENTER);
			XWPFRun titleRun = title.createRun();
			titleRun.setText(scorecardTitle(goalSheet));
			titleRun.setBold(true);
			titleRun.setFontSize(14);
			titleRun.setColor("17365D");

			XWPFParagraph metadata = document.createParagraph();
			metadata.setAlignment(ParagraphAlignment.CENTER);
			XWPFRun metadataRun = metadata.createRun();
			metadataRun.setText("Version No: 1.0    Date: " + LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE)
					+ "    Assessment Date: " + blank(goalSheet.getApprovedAt()));
			metadataRun.setFontSize(9);

			boolean corporate = isCorporateScorecard(goalSheet);
			boolean includeAssignedColumn = includeAssignedAppraiser && requiresAssignedAppraiser(goalSheet);
			String[] headers = headers(goalSheet, includeAssignedColumn);
			XWPFTable table = document.createTable(1, headers.length);
			table.setWidth("100%");
			setWordTableBorders(table);
			XWPFTableRow headerRow = table.getRow(0);
			for (int column = 0; column < headers.length; column++) {
				String fill = (corporate ? column == 7 || column == 10
						: column >= 5 && column <= 7 || column == 10) ? "00A651" : "17365D";
				setWordCell(headerRow.getCell(column), headers[column], true, "FFFFFF", fill,
						ParagraphAlignment.CENTER, 8);
			}

			List<GoalDTO> goals = goalSheet.getGoals() == null ? List.of() : goalSheet.getGoals();
			for (GoalDTO goal : goals) {
				XWPFTableRow row = table.createRow();
				List<Object> values = goalValues(goalSheet, goal, includeAssignedColumn);
				for (int column = 0; column < headers.length; column++) {
					setWordCell(row.getCell(column),
							formatColumnValue(goalSheet, column, values.get(column)),
							false, "000000", "FFFFFF", ParagraphAlignment.LEFT, 8);
				}
			}

			XWPFTableRow totalRow = table.createRow();
			for (int column = 0; column < headers.length; column++) {
				String text = switch (column) {
					case 0 -> "TOTAL";
					case 4 -> {
						Double total = totalWeightage(goalSheet, goals);
						yield total == null ? "" : percentage(total);
					}
					case 7 -> totalWeightedScore(goals).stripTrailingZeros().toPlainString();
					default -> "";
				};
				setWordCell(totalRow.getCell(column), text, true, "000000",
						column == 4 || column == 7 ? "00A651" : "FFFFFF",
						column == 0 ? ParagraphAlignment.LEFT : ParagraphAlignment.CENTER, 8);
			}

			document.createParagraph();
			XWPFTable signatures = document.createTable(1, 2);
			signatures.setWidth("100%");
			setWordTableBorders(signatures);
			setWordCell(signatures.getRow(0).getCell(0),
					"Scorecard owned by:\n\nName of employee\n" + blank(goalSheet.getEmployeeName()) + "\n("
							+ blank(goalSheet.getEmployeeDesignation()) + ")\n\nSignature: ______________________________",
					false, "000000", "FFFFFF", ParagraphAlignment.CENTER, 9);
			setWordCell(signatures.getRow(0).getCell(1),
					"Approved by:\n\n" + approvalPersonLabel(goalSheet) + "\n"
							+ blank(approvalPersonName(goalSheet)) + "\n("
							+ blank(approvalPersonDesignation(goalSheet)) + ")\nDepartment: "
							+ blank(approvalPersonDepartment(goalSheet))
							+ "\n\nSignature: ______________________________",
					false, "000000", "FFFFFF", ParagraphAlignment.CENTER, 9);

			document.write(output);
			return output.toByteArray();
		}
	}

	private static void setWordCell(XWPFTableCell cell, String text, boolean bold, String color, String fill,
			ParagraphAlignment alignment, int fontSize) {
		cell.setColor(fill);
		cell.setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER);
		XWPFParagraph paragraph = cell.getParagraphs().get(0);
		paragraph.setAlignment(alignment);
		XWPFRun run = paragraph.createRun();
		run.setFontFamily("Arial");
		run.setFontSize(fontSize);
		run.setBold(bold);
		run.setColor(color);
		String[] lines = text.split("\\R", -1);
		for (int index = 0; index < lines.length; index++) {
			if (index > 0) {
				run.addBreak();
			}
			run.setText(lines[index]);
		}
	}

	private static void setWordTableBorders(XWPFTable table) {
		XWPFTable.XWPFBorderType border = XWPFTable.XWPFBorderType.SINGLE;
		table.setTopBorder(border, 4, 0, "B7C9D6");
		table.setBottomBorder(border, 4, 0, "B7C9D6");
		table.setLeftBorder(border, 4, 0, "B7C9D6");
		table.setRightBorder(border, 4, 0, "B7C9D6");
		table.setInsideHBorder(border, 4, 0, "B7C9D6");
		table.setInsideVBorder(border, 4, 0, "B7C9D6");
	}

	private static String[] headers(GoalSheetDTO goalSheet, boolean includeAssignedAppraiser) {
		String[] baseHeaders = isCorporateScorecard(goalSheet) ? CORPORATE_HEADERS : REGULAR_HEADERS;
		if (!includeAssignedAppraiser) {
			return baseHeaders;
		}
		String[] headers = java.util.Arrays.copyOf(baseHeaders, baseHeaders.length + 1);
		headers[headers.length - 1] = isCorporateScorecard(goalSheet) ? "Assigned To" : "Assigned Appraiser";
		return headers;
	}

	private static boolean isCorporateScorecard(GoalSheetDTO goalSheet) {
		return "CorporateScorecard_Assessment".equals(goalSheet.getTemplateCode());
	}

	private static boolean requiresAssignedAppraiser(GoalSheetDTO goalSheet) {
		if (isCorporateScorecard(goalSheet)) {
			return true;
		}
		return GoalAppraiserEligibility.requiresAssignedAppraiser(goalSheet.getEmployeeDesignation());
	}

	private static String approvalPersonLabel(GoalSheetDTO goalSheet) {
		return requiresAssignedAppraiser(goalSheet) ? "Name of supervisor" : "Name of goal sheet creator";
	}

	private static String approvalPersonName(GoalSheetDTO goalSheet) {
		return requiresAssignedAppraiser(goalSheet) ? goalSheet.getSupervisorName() : goalSheet.getCreatorName();
	}

	private static String approvalPersonDesignation(GoalSheetDTO goalSheet) {
		return requiresAssignedAppraiser(goalSheet)
				? goalSheet.getSupervisorDesignation()
				: goalSheet.getCreatorDesignation();
	}

	private static String approvalPersonDepartment(GoalSheetDTO goalSheet) {
		return requiresAssignedAppraiser(goalSheet)
				? goalSheet.getSupervisorDepartmentName()
				: goalSheet.getCreatorDepartmentName();
	}

	private static List<Object> goalValues(GoalSheetDTO goalSheet, GoalDTO goal, boolean includeAssignedAppraiser) {
		List<Object> values;
		if (isCorporateScorecard(goalSheet)) {
			values = new ArrayList<>(List.of(
					blank(goal.getGoalTitle()),
					blank(goal.getMeasures()),
					blank(goal.getTarget()),
					calculationDetails(goal),
					goal.getWeightage() == null ? "" : goal.getWeightage(),
					blank(goal.getActualValue()),
					ratingValue(goal.getRatingDone()),
					goal.getWeightedScore() == null ? "" : goal.getWeightedScore(),
					ratingGuideline(goal),
					blank(goal.getRationale()),
					blank(goal.getRemarks())));
		} else {
			values = new ArrayList<>(List.of(
					blank(goal.getGoalTitle()),
					blank(goal.getMeasures()),
					blank(goal.getTarget()),
					calculationDetails(goal),
					goal.getWeightage() == null ? "" : goal.getWeightage(),
					goal.getProgressPercentage() == null ? "" : goal.getProgressPercentage(),
					ratingValue(goal.getRatingDone()),
					goal.getWeightedScore() == null ? "" : goal.getWeightedScore(),
					ratingGuideline(goal),
					blank(goal.getRationale()),
					rationaleDetails(goal),
					blank(goal.getRemarks())));
		}
		if (includeAssignedAppraiser) {
			values.add(blank(goal.getAssignedEmployeeName()));
		}
		return values;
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

	private static String calculationDetails(GoalDTO goal) {
		List<String> details = new ArrayList<>();
		addDetail(details, "Version", goal.getVersionNumber());
		addDetail(details, "Primary BSC perspective", goal.getBscPerspectiveName());
		addDetail(details, "Start date", goal.getStartDate());
		addDetail(details, "Due date", goal.getDeadline());
		addDetail(details, "Minimum actual-value limit", goal.getActualValueMinimum());
		addDetail(details, "Maximum actual-value limit", goal.getActualValueMaximum());
		addDetail(details, "Completion evidence", goal.getCompletionEvidence());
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

	private static String formatColumnValue(GoalSheetDTO goalSheet, int column, Object value) {
		if ((column == 4 || (!isCorporateScorecard(goalSheet) && column == 5)) && value instanceof Number number) {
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

	private static BigDecimal totalWeightedScore(List<GoalDTO> goals) {
		return goals.stream()
				.map(GoalDTO::getWeightedScore)
				.filter(score -> score != null)
				.map(BigDecimal::valueOf)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static String scorecardTitle(GoalSheetDTO goalSheet) {
		String year = Integer.toString(GoalSheetFinancialYear.nextFinancialYear());
		if (isCorporateScorecard(goalSheet)) {
			return "Corporate Scorecard Assessment for the Financial year " + year;
		}
		String designation = blank(goalSheet.getEmployeeDesignation());
		return "Goal Sheet of " + designation + " for the Financial year " + year;
	}

	private static float goalRowHeight(List<Object> values, boolean corporate) {
		int[] columnWidths = corporate
				? new int[] { 28, 24, 21, 30, 12, 12, 12, 12, 31, 32, 26 }
				: new int[] { 28, 24, 21, 30, 12, 12, 12, 12, 31, 24, 34, 26 };
		if (values.size() > columnWidths.length) {
			columnWidths = java.util.Arrays.copyOf(columnWidths, values.size());
			columnWidths[columnWidths.length - 1] = 24;
		}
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
		ClassPathResource resource = new ClassPathResource(
				"static/images/Logos/Logos/Primary Logo/PNG/Logo_Primary.png");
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
		ClassPathResource resource = new ClassPathResource(
				"static/images/Logos/Logos/Primary Logo/PNG/Logo_Primary.png");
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
