package com.holdingfetcher.service;

import com.holdingfetcher.model.Holding;
import com.holdingfetcher.model.MutualFundHolding;
import com.holdingfetcher.model.Portfolio;
import com.holdingfetcher.model.Position;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

@Service
public class ExcelExportService {

    private static final String SHEET_DAY_WISE = "Day-wise Record";
    private static final String SHEET_DETAILED_SUMMARY = "Detailed Portfolio Summary";

    private static final String[] DAY_WISE_HEADERS = {
        "Date", "Total Invested", "Current Value", "Total P&L", "Overall Return %",
        "Equity Invested", "Equity Current", "Equity P&L",
        "MF Invested", "MF Current", "MF P&L",
        "Positions P&L", "Stocks Count", "MF Count"
    };

    private static final String[] EQUITY_HEADERS = {
        "Symbol", "Company Name", "ISIN", "Exchange",
        "Quantity", "Avg Price", "Last Price", "Invested Value", "Current Value", "P&L", "Day Change %"
    };

    private static final String[] MF_HEADERS = {
        "Fund / Scheme Name", "Folio No.", "ISIN",
        "Units Held", "Purchase NAV (Avg)", "Current NAV", "Invested Value", "Current Value", "P&L", "NAV Date"
    };

    private static final String[] POSITION_HEADERS = {
        "Trading Symbol", "Exchange", "Product", "Quantity", "Avg Price", "Last Price", "P&L", "Realised", "Unrealised"
    };

    /**
     * Records day-wise portfolio history and maintains the detailed portfolio summary
     * in exactly two sheets:
     * 1. 'Day-wise Record' (appends or updates today's snapshot)
     * 2. 'Detailed Portfolio Summary' (detailed breakdown of equities and mutual funds)
     */
    public void recordDailyPortfolio(Portfolio portfolio, Path masterPath) throws IOException {
        ensureParentDirectory(masterPath);

        Workbook workbook;
        if (Files.exists(masterPath) && Files.size(masterPath) > 0) {
            byte[] fileBytes = Files.readAllBytes(masterPath);
            try (ByteArrayInputStream bais = new ByteArrayInputStream(fileBytes)) {
                workbook = new XSSFWorkbook(bais);
            }
        } else {
            workbook = new XSSFWorkbook();
        }

        try (workbook) {
            Styles styles = new Styles(workbook);

            // 1. Maintain Sheet 1: Day-wise Record
            updateDayWiseSheet(workbook, portfolio, styles);

            // 2. Maintain Sheet 2: Detailed Portfolio Summary
            updateDetailedSummarySheet(workbook, portfolio, styles);

            // Ensure correct sheet ordering: Sheet 0 = Day-wise Record, Sheet 1 = Detailed Portfolio Summary
            setSheetOrder(workbook, SHEET_DAY_WISE, 0);
            setSheetOrder(workbook, SHEET_DETAILED_SUMMARY, 1);

            // Force Excel to recalculate all formulas across all sheets when opened
            workbook.setForceFormulaRecalculation(true);
            try {
                workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            } catch (Exception ignored) {
                // If any formula uses unsupported functions, ignore so file write still succeeds
            }

            try {
                try (FileOutputStream fileOut = new FileOutputStream(masterPath.toFile())) {
                    workbook.write(fileOut);
                }
            } catch (IOException e) {
                if (e.getMessage() != null && e.getMessage().contains("used by another process")) {
                    Path backupPath = masterPath.resolveSibling(masterPath.getFileName().toString().replace(".xlsx", "_backup.xlsx"));
                    try (FileOutputStream fileOut = new FileOutputStream(backupPath.toFile())) {
                        workbook.write(fileOut);
                    }
                    throw new IOException(String.format("Cannot write to '%s' because it is open in Microsoft Excel. Please close the file. (Temporary snapshot saved to '%s')", masterPath.getFileName(), backupPath.getFileName()), e);
                }
                throw e;
            }
        }
    }


    private void updateDayWiseSheet(Workbook workbook, Portfolio portfolio, Styles styles) {
        Sheet sheet = workbook.getSheet(SHEET_DAY_WISE);
        if (sheet == null) {
            sheet = workbook.createSheet(SHEET_DAY_WISE);
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < DAY_WISE_HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(DAY_WISE_HEADERS[i]);
                cell.setCellStyle(styles.headerStyle);
            }
        }

        String today = LocalDate.now().toString();
        int targetRowIdx = -1;

        // Check if row for today already exists to update it rather than duplicating
        for (int r = 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row != null && row.getCell(0) != null) {
                String dateVal = row.getCell(0).getStringCellValue();
                if (today.equalsIgnoreCase(dateVal)) {
                    targetRowIdx = r;
                    break;
                }
            }
        }

        if (targetRowIdx == -1) {
            targetRowIdx = sheet.getLastRowNum() < 0 ? 1 : sheet.getLastRowNum() + 1;
        }

        Row row = sheet.getRow(targetRowIdx);
        if (row == null) {
            row = sheet.createRow(targetRowIdx);
        }

        double totalInvested = portfolio.totalInvested();
        double returnPct = totalInvested > 0 ? (portfolio.totalPnl() / totalInvested) : 0.0;

        createCell(row, 0, today, styles.textStyle);
        createNumericCell(row, 1, portfolio.totalInvested(), styles.currencyStyle);
        createNumericCell(row, 2, portfolio.totalCurrent(), styles.currencyStyle);
        createNumericCell(row, 3, portfolio.totalPnl(), styles.currencyStyle);
        createNumericCell(row, 4, returnPct, styles.percentStyle);

        createNumericCell(row, 5, portfolio.totalEquityInvested(), styles.currencyStyle);
        createNumericCell(row, 6, portfolio.totalEquityCurrent(), styles.currencyStyle);
        createNumericCell(row, 7, portfolio.totalEquityPnl(), styles.currencyStyle);

        createNumericCell(row, 8, portfolio.totalMfInvested(), styles.currencyStyle);
        createNumericCell(row, 9, portfolio.totalMfCurrent(), styles.currencyStyle);
        createNumericCell(row, 10, portfolio.totalMfPnl(), styles.currencyStyle);

        createNumericCell(row, 11, portfolio.totalPositionsPnl(), styles.currencyStyle);
        createNumericCell(row, 12, portfolio.equityHoldings().size(), styles.integerStyle);
        createNumericCell(row, 13, portfolio.mutualFunds().size(), styles.integerStyle);

        autoSizeColumns(sheet, 0, DAY_WISE_HEADERS.length - 1);
    }

    private void updateDetailedSummarySheet(Workbook workbook, Portfolio portfolio, Styles styles) {
        Sheet sheet = workbook.getSheet(SHEET_DETAILED_SUMMARY);
        if (sheet != null) {
            // Remove existing rows to preserve the sheet instance and avoid breaking external formulas in other sheets
            for (int i = sheet.getLastRowNum(); i >= 0; i--) {
                Row row = sheet.getRow(i);
                if (row != null) {
                    sheet.removeRow(row);
                }
            }
        } else {
            sheet = workbook.createSheet(SHEET_DETAILED_SUMMARY);
        }
        int currentRow = 0;

        // -------------------------------------------------------------
        // SECTION 1: EXECUTIVE PORTFOLIO SUMMARY & ASSET ALLOCATION
        // -------------------------------------------------------------
        Row titleRow = sheet.createRow(currentRow++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("PORTFOLIO SUMMARY & ASSET ALLOCATION");
        titleCell.setCellStyle(styles.titleStyle);

        Row dateRow = sheet.createRow(currentRow++);
        Cell dateCell = dateRow.createCell(0);
        dateCell.setCellValue("As of Date: " + LocalDate.now());
        dateCell.setCellStyle(styles.boldTextStyle);

        currentRow++; // empty row

        Row sumHeaderRow = sheet.createRow(currentRow++);
        String[] sumHeaders = {"Asset Class", "Invested Value", "Current Value", "Total P&L", "Overall Return %"};
        for (int i = 0; i < sumHeaders.length; i++) {
            Cell cell = sumHeaderRow.createCell(i);
            cell.setCellValue(sumHeaders[i]);
            cell.setCellStyle(styles.headerStyle);
        }

        int eqSummaryRowIdx = currentRow;
        Row eqSummaryRow = sheet.createRow(currentRow++);
        createCell(eqSummaryRow, 0, "Equity Holdings", styles.boldTextStyle);
        createNumericCell(eqSummaryRow, 1, portfolio.totalEquityInvested(), styles.currencyStyle);
        createNumericCell(eqSummaryRow, 2, portfolio.totalEquityCurrent(), styles.currencyStyle);
        createNumericCell(eqSummaryRow, 3, portfolio.totalEquityPnl(), styles.currencyStyle);
        createFormulaCell(eqSummaryRow, 4, "IFERROR((C" + (eqSummaryRowIdx + 1) + "-B" + (eqSummaryRowIdx + 1) + ")/B" + (eqSummaryRowIdx + 1) + ", 0)", styles.percentStyle);

        int mfSummaryRowIdx = currentRow;
        Row mfSummaryRow = sheet.createRow(currentRow++);
        createCell(mfSummaryRow, 0, "Mutual Funds", styles.boldTextStyle);
        createNumericCell(mfSummaryRow, 1, portfolio.totalMfInvested(), styles.currencyStyle);
        createNumericCell(mfSummaryRow, 2, portfolio.totalMfCurrent(), styles.currencyStyle);
        createNumericCell(mfSummaryRow, 3, portfolio.totalMfPnl(), styles.currencyStyle);
        createFormulaCell(mfSummaryRow, 4, "IFERROR((C" + (mfSummaryRowIdx + 1) + "-B" + (mfSummaryRowIdx + 1) + ")/B" + (mfSummaryRowIdx + 1) + ", 0)", styles.percentStyle);

        int posSummaryRowIdx = currentRow;
        Row posSummaryRow = sheet.createRow(currentRow++);
        createCell(posSummaryRow, 0, "Positions (F&O / Day)", styles.boldTextStyle);
        createNumericCell(posSummaryRow, 1, 0.0, styles.currencyStyle);
        createNumericCell(posSummaryRow, 2, 0.0, styles.currencyStyle);
        createNumericCell(posSummaryRow, 3, portfolio.totalPositionsPnl(), styles.currencyStyle);
        createCell(posSummaryRow, 4, "-", styles.textStyle);

        int grandTotalRowIdx = currentRow;
        Row grandTotalRow = sheet.createRow(currentRow++);
        createCell(grandTotalRow, 0, "TOTAL PORTFOLIO", styles.totalLabelStyle);
        createFormulaCell(grandTotalRow, 1, "SUM(B" + (eqSummaryRowIdx + 1) + ":B" + (posSummaryRowIdx + 1) + ")", styles.totalCurrencyStyle);
        createFormulaCell(grandTotalRow, 2, "SUM(C" + (eqSummaryRowIdx + 1) + ":C" + (posSummaryRowIdx + 1) + ")", styles.totalCurrencyStyle);
        createFormulaCell(grandTotalRow, 3, "SUM(D" + (eqSummaryRowIdx + 1) + ":D" + (posSummaryRowIdx + 1) + ")", styles.totalCurrencyStyle);
        createFormulaCell(grandTotalRow, 4, "IFERROR((C" + (grandTotalRowIdx + 1) + "-B" + (grandTotalRowIdx + 1) + ")/B" + (grandTotalRowIdx + 1) + ", 0)", styles.totalPercentStyle);

        currentRow += 2; // spacing

        // -------------------------------------------------------------
        // SECTION 2: DETAILED EQUITY HOLDINGS
        // -------------------------------------------------------------
        Row eqBannerRow = sheet.createRow(currentRow++);
        Cell eqBannerCell = eqBannerRow.createCell(0);
        eqBannerCell.setCellValue("EQUITY HOLDINGS DETAILS");
        eqBannerCell.setCellStyle(styles.subTitleStyle);

        Row eqHeaderRow = sheet.createRow(currentRow++);
        for (int i = 0; i < EQUITY_HEADERS.length; i++) {
            Cell cell = eqHeaderRow.createCell(i);
            cell.setCellValue(EQUITY_HEADERS[i]);
            cell.setCellStyle(styles.headerStyle);
        }

        int eqDataStart = currentRow + 1; // 1-based row index for formulas
        if (!portfolio.equityHoldings().isEmpty()) {
            for (Holding h : portfolio.equityHoldings()) {
                Row row = sheet.createRow(currentRow++);
                double investedValue = h.quantity() * h.averagePrice();
                double currentValue = h.quantity() * h.lastPrice();

                createCell(row, 0, h.tradingSymbol() != null ? h.tradingSymbol() : "", styles.textStyle);
                createCell(row, 1, h.companyName() != null ? h.companyName() : "", styles.textStyle);
                createCell(row, 2, h.isin() != null ? h.isin() : "", styles.textStyle);
                createCell(row, 3, h.exchange() != null ? h.exchange() : "", styles.textStyle);

                createNumericCell(row, 4, h.quantity(), styles.integerStyle);
                createNumericCell(row, 5, h.averagePrice(), styles.currencyStyle);
                createNumericCell(row, 6, h.lastPrice(), styles.currencyStyle);
                createNumericCell(row, 7, investedValue, styles.currencyStyle);
                createNumericCell(row, 8, currentValue, styles.currencyStyle);
                createNumericCell(row, 9, h.pnl(), styles.currencyStyle);
                createNumericCell(row, 10, h.dayChangePercentage() / 100.0, styles.percentStyle);
            }

            int eqDataEnd = currentRow;
            Row eqTotalRow = sheet.createRow(currentRow++);
            createCell(eqTotalRow, 0, "TOTAL EQUITIES", styles.totalLabelStyle);

            createFormulaCell(eqTotalRow, 4, "SUM(E" + eqDataStart + ":E" + eqDataEnd + ")", styles.totalIntStyle);
            createFormulaCell(eqTotalRow, 7, "SUM(H" + eqDataStart + ":H" + eqDataEnd + ")", styles.totalCurrencyStyle);
            createFormulaCell(eqTotalRow, 8, "SUM(I" + eqDataStart + ":I" + eqDataEnd + ")", styles.totalCurrencyStyle);
            createFormulaCell(eqTotalRow, 9, "SUM(J" + eqDataStart + ":J" + eqDataEnd + ")", styles.totalCurrencyStyle);
        } else {
            Row noDataRow = sheet.createRow(currentRow++);
            createCell(noDataRow, 0, "No Equity Holdings Found", styles.textStyle);
        }

        currentRow += 2; // spacing

        // -------------------------------------------------------------
        // SECTION 3: DETAILED MUTUAL FUNDS
        // -------------------------------------------------------------
        Row mfBannerRow = sheet.createRow(currentRow++);
        Cell mfBannerCell = mfBannerRow.createCell(0);
        mfBannerCell.setCellValue("MUTUAL FUNDS DETAILS");
        mfBannerCell.setCellStyle(styles.subTitleStyle);

        Row mfHeaderRow = sheet.createRow(currentRow++);
        for (int i = 0; i < MF_HEADERS.length; i++) {
            Cell cell = mfHeaderRow.createCell(i);
            cell.setCellValue(MF_HEADERS[i]);
            cell.setCellStyle(styles.headerStyle);
        }

        int mfDataStart = currentRow + 1;
        if (!portfolio.mutualFunds().isEmpty()) {
            for (MutualFundHolding mf : portfolio.mutualFunds()) {
                Row row = sheet.createRow(currentRow++);

                createCell(row, 0, mf.fundName() != null ? mf.fundName() : "", styles.textStyle);
                createCell(row, 1, mf.folio() != null ? mf.folio() : "", styles.textStyle);
                createCell(row, 2, mf.isin() != null ? mf.isin() : "", styles.textStyle);

                createNumericCell(row, 3, mf.quantity(), styles.unitsStyle);
                createNumericCell(row, 4, mf.averagePrice(), styles.currencyStyle);
                createNumericCell(row, 5, mf.lastPrice(), styles.currencyStyle);
                createNumericCell(row, 6, mf.investedValue(), styles.currencyStyle);
                createNumericCell(row, 7, mf.currentValue(), styles.currencyStyle);
                createNumericCell(row, 8, mf.pnl(), styles.currencyStyle);
                createCell(row, 9, mf.lastPriceDate() != null ? mf.lastPriceDate() : "", styles.textStyle);
            }

            int mfDataEnd = currentRow;
            Row mfTotalRow = sheet.createRow(currentRow++);
            createCell(mfTotalRow, 0, "TOTAL MUTUAL FUNDS", styles.totalLabelStyle);

            createFormulaCell(mfTotalRow, 3, "SUM(D" + mfDataStart + ":D" + mfDataEnd + ")", styles.totalUnitsStyle);
            createFormulaCell(mfTotalRow, 6, "SUM(G" + mfDataStart + ":G" + mfDataEnd + ")", styles.totalCurrencyStyle);
            createFormulaCell(mfTotalRow, 7, "SUM(H" + mfDataStart + ":H" + mfDataEnd + ")", styles.totalCurrencyStyle);
            createFormulaCell(mfTotalRow, 8, "SUM(I" + mfDataStart + ":I" + mfDataEnd + ")", styles.totalCurrencyStyle);
        } else {
            Row noDataRow = sheet.createRow(currentRow++);
            createCell(noDataRow, 0, "No Mutual Fund Holdings Found", styles.textStyle);
        }

        // -------------------------------------------------------------
        // SECTION 4: POSITIONS (IF ANY)
        // -------------------------------------------------------------
        if (!portfolio.positions().isEmpty()) {
            currentRow += 2;
            Row posBannerRow = sheet.createRow(currentRow++);
            Cell posBannerCell = posBannerRow.createCell(0);
            posBannerCell.setCellValue("OPEN POSITIONS DETAILS");
            posBannerCell.setCellStyle(styles.subTitleStyle);

            Row posHeaderRow = sheet.createRow(currentRow++);
            for (int i = 0; i < POSITION_HEADERS.length; i++) {
                Cell cell = posHeaderRow.createCell(i);
                cell.setCellValue(POSITION_HEADERS[i]);
                cell.setCellStyle(styles.headerStyle);
            }

            int posDataStart = currentRow + 1;
            for (Position p : portfolio.positions()) {
                Row row = sheet.createRow(currentRow++);
                createCell(row, 0, p.tradingSymbol() != null ? p.tradingSymbol() : "", styles.textStyle);
                createCell(row, 1, p.exchange() != null ? p.exchange() : "", styles.textStyle);
                createCell(row, 2, p.product() != null ? p.product() : "", styles.textStyle);
                createNumericCell(row, 3, p.quantity(), styles.integerStyle);
                createNumericCell(row, 4, p.averagePrice(), styles.currencyStyle);
                createNumericCell(row, 5, p.lastPrice(), styles.currencyStyle);
                createNumericCell(row, 6, p.pnl(), styles.currencyStyle);
                createNumericCell(row, 7, p.realised(), styles.currencyStyle);
                createNumericCell(row, 8, p.unrealised(), styles.currencyStyle);
            }

            int posDataEnd = currentRow;
            Row posTotalRow = sheet.createRow(currentRow++);
            createCell(posTotalRow, 0, "TOTAL POSITIONS", styles.totalLabelStyle);
            createFormulaCell(posTotalRow, 6, "SUM(G" + posDataStart + ":G" + posDataEnd + ")", styles.totalCurrencyStyle);
            createFormulaCell(posTotalRow, 7, "SUM(H" + posDataStart + ":H" + posDataEnd + ")", styles.totalCurrencyStyle);
            createFormulaCell(posTotalRow, 8, "SUM(I" + posDataStart + ":I" + posDataEnd + ")", styles.totalCurrencyStyle);
        }

        autoSizeColumns(sheet, 0, Math.max(EQUITY_HEADERS.length, MF_HEADERS.length) - 1);
    }

    private void setSheetOrder(Workbook workbook, String sheetName, int targetIndex) {
        int currentIndex = workbook.getSheetIndex(sheetName);
        if (currentIndex != -1 && currentIndex != targetIndex) {
            workbook.setSheetOrder(sheetName, targetIndex);
        }
    }

    private void ensureParentDirectory(Path outputPath) throws IOException {
        if (outputPath.getParent() != null) {
            Files.createDirectories(outputPath.getParent());
        }
    }

    private void autoSizeColumns(Sheet sheet, int startCol, int endCol) {
        for (int i = startCol; i <= endCol; i++) {
            sheet.autoSizeColumn(i);
            sheet.setColumnWidth(i, Math.max(sheet.getColumnWidth(i) + 1200, 3400));
        }
    }

    private void createCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void createNumericCell(Row row, int col, double value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void createFormulaCell(Row row, int col, String formula, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellFormula(formula);
        cell.setCellStyle(style);
    }

    private static class Styles {
        final CellStyle titleStyle;
        final CellStyle subTitleStyle;
        final CellStyle headerStyle;
        final CellStyle textStyle;
        final CellStyle boldTextStyle;
        final CellStyle integerStyle;
        final CellStyle unitsStyle;
        final CellStyle currencyStyle;
        final CellStyle percentStyle;
        final CellStyle totalLabelStyle;
        final CellStyle totalIntStyle;
        final CellStyle totalUnitsStyle;
        final CellStyle totalCurrencyStyle;
        final CellStyle totalPercentStyle;

        Styles(Workbook workbook) {
            DataFormat df = workbook.createDataFormat();

            titleStyle = workbook.createCellStyle();
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleStyle.setFont(titleFont);

            subTitleStyle = workbook.createCellStyle();
            Font subTitleFont = workbook.createFont();
            subTitleFont.setBold(true);
            subTitleFont.setFontHeightInPoints((short) 11);
            subTitleStyle.setFont(subTitleFont);

            headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.MEDIUM);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);

            textStyle = workbook.createCellStyle();

            boldTextStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            boldTextStyle.setFont(boldFont);

            integerStyle = workbook.createCellStyle();
            integerStyle.setDataFormat(df.getFormat("#,##0"));

            unitsStyle = workbook.createCellStyle();
            unitsStyle.setDataFormat(df.getFormat("#,##0.000"));

            currencyStyle = workbook.createCellStyle();
            currencyStyle.setDataFormat(df.getFormat("#,##0.00"));

            percentStyle = workbook.createCellStyle();
            percentStyle.setDataFormat(df.getFormat("0.0000%"));

            totalLabelStyle = workbook.createCellStyle();
            totalLabelStyle.setFont(boldFont);
            setAccountingBorders(totalLabelStyle);

            totalIntStyle = workbook.createCellStyle();
            totalIntStyle.setFont(boldFont);
            totalIntStyle.setDataFormat(df.getFormat("#,##0"));
            setAccountingBorders(totalIntStyle);

            totalUnitsStyle = workbook.createCellStyle();
            totalUnitsStyle.setFont(boldFont);
            totalUnitsStyle.setDataFormat(df.getFormat("#,##0.000"));
            setAccountingBorders(totalUnitsStyle);

            totalCurrencyStyle = workbook.createCellStyle();
            totalCurrencyStyle.setFont(boldFont);
            totalCurrencyStyle.setDataFormat(df.getFormat("#,##0.00"));
            setAccountingBorders(totalCurrencyStyle);

            totalPercentStyle = workbook.createCellStyle();
            totalPercentStyle.setFont(boldFont);
            totalPercentStyle.setDataFormat(df.getFormat("0.0000%"));
            setAccountingBorders(totalPercentStyle);
        }

        private void setAccountingBorders(CellStyle style) {
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.DOUBLE);
        }
    }
}
