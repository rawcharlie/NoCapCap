package com.holdingfetcher.service;

import com.holdingfetcher.model.Holding;
import com.holdingfetcher.model.MutualFundHolding;
import com.holdingfetcher.model.Portfolio;
import com.holdingfetcher.model.Position;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExcelExportServiceTest {

    private ExcelExportService service;

    @BeforeEach
    void setUp() {
        service = new ExcelExportService();
    }

    @Test
    void testRecordDailyPortfolio_twoSheets(@TempDir Path tempDir) throws IOException {
        Path masterPath = tempDir.resolve("portfolio_master.xlsx");

        List<Holding> equities = List.of(
                new Holding("TCS", "Tata Consultancy Services", "INE467B01029", "NSE", 10, 3500.0, 3600.0, 1000.0, 2.5),
                new Holding("INFY", "Infosys Ltd", "INE009A01021", "NSE", 20, 1400.0, 1450.0, 1000.0, -0.8)
        );

        List<MutualFundHolding> mutualFunds = List.of(
                new MutualFundHolding("Parag Parikh Flexi Cap Fund", "12345/67", "INF879O01027", 100.5, 50.0, 60.0, 1005.0, "2026-11-28")
        );

        List<Position> positions = List.of(
                new Position("NIFTY26NOV24500CE", "NFO", "D", 50, 100.0, 120.0, 1000.0, 0.0, 1000.0)
        );

        Portfolio portfolio = new Portfolio(equities, mutualFunds, positions);
        service.recordDailyPortfolio(portfolio, masterPath);

        assertTrue(Files.exists(masterPath), "Master workbook should be created");

        try (FileInputStream fis = new FileInputStream(masterPath.toFile());
             Workbook workbook = new XSSFWorkbook(fis)) {

            // Must have exactly two sheets
            assertEquals(2, workbook.getNumberOfSheets(), "Workbook must maintain exactly two sheets");
            assertEquals("Day-wise Record", workbook.getSheetName(0));
            assertEquals("Detailed Portfolio Summary", workbook.getSheetName(1));

            // 1. Verify Sheet 1: Day-wise Record
            Sheet dayWiseSheet = workbook.getSheetAt(0);
            Row headerRow = dayWiseSheet.getRow(0);
            assertNotNull(headerRow);
            assertEquals("Date", headerRow.getCell(0).getStringCellValue());
            assertEquals("Total Invested", headerRow.getCell(1).getStringCellValue());
            assertEquals("Current Value", headerRow.getCell(2).getStringCellValue());
            assertEquals("Total P&L", headerRow.getCell(3).getStringCellValue());

            Row todayRow = dayWiseSheet.getRow(1);
            assertNotNull(todayRow);
            assertEquals(LocalDate.now().toString(), todayRow.getCell(0).getStringCellValue());
            assertEquals(portfolio.totalInvested(), todayRow.getCell(1).getNumericCellValue(), 0.01);
            assertEquals(portfolio.totalCurrent(), todayRow.getCell(2).getNumericCellValue(), 0.01);
            assertEquals(portfolio.totalPnl(), todayRow.getCell(3).getNumericCellValue(), 0.01);

            // 2. Verify Sheet 2: Detailed Portfolio Summary
            Sheet detailedSheet = workbook.getSheetAt(1);
            assertNotNull(detailedSheet);
            assertEquals("PORTFOLIO SUMMARY & ASSET ALLOCATION", detailedSheet.getRow(0).getCell(0).getStringCellValue());

            // Check that Detailed sheet contains both Equity and Mutual Funds sections
            boolean foundEquitySection = false;
            boolean foundMfSection = false;
            for (int r = 0; r <= detailedSheet.getLastRowNum(); r++) {
                Row rRow = detailedSheet.getRow(r);
                if (rRow != null && rRow.getCell(0) != null) {
                    String val = rRow.getCell(0).getStringCellValue();
                    if ("EQUITY HOLDINGS DETAILS".equals(val)) {
                        foundEquitySection = true;
                    }
                    if ("MUTUAL FUNDS DETAILS".equals(val)) {
                        foundMfSection = true;
                    }
                }
            }
            assertTrue(foundEquitySection, "Detailed sheet must contain Equity Holdings Details section");
            assertTrue(foundMfSection, "Detailed sheet must contain Mutual Funds Details section");
        }
    }

    @Test
    void testRecordDailyPortfolio_updatesSameDayRowWithoutDuplicating(@TempDir Path tempDir) throws IOException {
        Path masterPath = tempDir.resolve("portfolio_master.xlsx");

        Portfolio p1 = new Portfolio(
                List.of(new Holding("TCS", "Tata Consultancy Services", "INE467B01029", "NSE", 10, 3500.0, 3600.0, 1000.0, 2.5)),
                List.of(),
                List.of()
        );
        service.recordDailyPortfolio(p1, masterPath);

        Portfolio p2 = new Portfolio(
                List.of(new Holding("TCS", "Tata Consultancy Services", "INE467B01029", "NSE", 10, 3500.0, 3800.0, 3000.0, 5.0)),
                List.of(),
                List.of()
        );
        service.recordDailyPortfolio(p2, masterPath);

        try (FileInputStream fis = new FileInputStream(masterPath.toFile());
             Workbook workbook = new XSSFWorkbook(fis)) {
            Sheet dayWiseSheet = workbook.getSheet("Day-wise Record");
            // Header is row 0, today's entry is row 1. It shouldn't create row 2.
            assertEquals(1, dayWiseSheet.getLastRowNum(), "Should update today's existing row rather than appending a duplicate date row");
            Row updatedRow = dayWiseSheet.getRow(1);
            assertEquals(p2.totalCurrent(), updatedRow.getCell(2).getNumericCellValue(), 0.01);
        }
    }
}
