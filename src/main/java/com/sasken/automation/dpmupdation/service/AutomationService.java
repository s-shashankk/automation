package com.sasken.automation.dpmupdation.service;

import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.model.*;
import org.springframework.stereotype.Service;

import java.util.*;	

@Service
public class AutomationService {
	   private final Sheets sheets;

	    private static final String DPM_LINK_PREFIX =
	            "https://idart.mot.com/browse/";

	    public AutomationService(Sheets sheets) {
	        this.sheets = sheets;
	    }

	    // =====================================================
	    // ENTRY POINT
	    // =====================================================
	    public String writeHello(String validationSheetUrl, String workbookSheetUrl) {

	        String validationSpreadsheetId = extractSpreadsheetId(validationSheetUrl);
	        int validationGid = extractGid(validationSheetUrl);

	        String workbookSpreadsheetId = extractSpreadsheetId(workbookSheetUrl);
	        int workbookGid = extractGid(workbookSheetUrl);

	        Sheet validationSheet = loadSheetByGid(validationSpreadsheetId, validationGid);
	        Sheet workbookSheet   = loadSheetByGid(workbookSpreadsheetId, workbookGid);

	        String workbookTab = workbookSheet.getProperties().getTitle();
	        System.out.println("Updating tab: " + workbookTab);

	        // =====================================================
	        // READ VALIDATION SHEET
	        // =====================================================
	        List<RowData> vRows = validationSheet.getData().get(0).getRowData();
	        int headerRowIndex = -1;
	        Map<String, Integer> vHeader = null;

	        for (int i = 0; i < vRows.size(); i++) {
	            Map<String, Integer> h = mapHeaders(vRows.get(i));
	            if (h.containsKey("carrier") && h.containsKey("dpm")) {
	                headerRowIndex = i;
	                vHeader = h;
	                break;
	            }
	        }

	        if (headerRowIndex == -1) {
	            throw new RuntimeException("Validation header not found ❌");
	        }

	        System.out.println("Validation header found at row: " + (headerRowIndex + 1));

	        int vCarrier = requireHeader(vHeader, "carrier");
	        int vRo      = requireHeader(vHeader, "ro.carrier");
	        int vDpm     = requireHeader(vHeader, "dpm");
	        int vElabel  = requireHeader(vHeader, "elabel");

	        List<ValidationRow> validations = new ArrayList<>();

	        String lastRo = null, lastDpm = null, lastElabel = "default";

	        for (int r = headerRowIndex + 1; r < vRows.size(); r++) {

	            List<CellData> cells = vRows.get(r).getValues();
	            if (containsEnd(cells)) {
	                System.out.println("END found in validation at row: " + (r + 1));
	                break;
	            }

	            CellData carrierCell = getCell(cells, vCarrier);
	            List<String> carriers = extractFromValueAndNotes(carrierCell);

	            lastRo     = readMerged(cells, vRo, lastRo);
	            lastDpm    = readMerged(cells, vDpm, lastDpm);
	            lastElabel = defaultIfEmpty(readMerged(cells, vElabel, lastElabel));

	            for (String raw : carriers) {
	                for (CarrierCountry cc : splitCarrierCountrySmart(raw)) {
	                    validations.add(new ValidationRow(
	                            cc.carrier,
	                            cc.country,
	                            lastRo,
	                            lastDpm,
	                            lastElabel
	                    ));
	                }
	            }
	        }

	        // =====================================================
	        // READ WORKBOOK
	        // =====================================================
	        List<RowData> wRows = workbookSheet.getData().get(0).getRowData();
	        int wbHeaderRowIndex = -1;
	        Map<String, Integer> wHeader = null;

	        for (int i = 0; i < wRows.size(); i++) {
	            Map<String, Integer> h = mapHeaders(wRows.get(i));
	            if (h.containsKey("carrier")
	                    && h.containsKey("country")
	                    && h.containsKey("dpmcr")) {
	                wbHeaderRowIndex = i;
	                wHeader = h;
	                break;
	            }
	        }

	        if (wbHeaderRowIndex == -1) {
	            throw new RuntimeException("Workbook header not found ❌");
	        }

	        System.out.println("Workbook header found at row: " + (wbHeaderRowIndex + 1));

	        int wbCarrier = requireHeader(wHeader, "carrier");
	        int wbCountry = requireHeader(wHeader, "country");
	        int wbRo      = requireHeader(wHeader, "ro.carrier");
	        int wbChannel = requireHeader(wHeader, "channel id", "channel id download");
	        int wbElabel  = requireHeader(wHeader, "e-label file");
	        int wbDpmCr   = requireHeader(wHeader, "dpm cr");

	        List<Request> requests = new ArrayList<>();

	        // =====================================================
	        // MATCH & UPDATE
	        // =====================================================
	        for (int r = wbHeaderRowIndex + 1; r < wRows.size(); r++) {

	            RowData row = wRows.get(r);
	            if (row == null || row.getValues() == null) continue;

	            List<CellData> cells = row.getValues();

	            if (containsEnd(cells)) {
	                System.out.println("END found in workbook at row: " + (r + 1));
	                break;
	            }

	            String carrier = readCell(cells, wbCarrier);
	            String country = readCell(cells, wbCountry);
	            String ro      = readCell(cells, wbRo);
	            String channel = readCell(cells, wbChannel);
	            String elabel  = defaultIfEmpty(readCell(cells, wbElabel));

	            // Skip non-data rows silently
	            if (carrier == null && country == null && ro == null) {
	                continue;
	            }

	            boolean matched = false;
	            String failureReason = null;

	            for (ValidationRow vr : validations) {

	                if (!eq(carrier, vr.carrier)) {
	                    failureReason = "carrier mismatch";
	                    continue;
	                }

	                if (!eq(country, vr.country)) {
	                    failureReason = "country mismatch";
	                    continue;
	                }

	                if (hasChannel(channel)) {
	                    if (!eq(channel, vr.roCarrier)) {
	                        failureReason = "channel id mismatch";
	                        continue;
	                    }
	                } else {
	                    if (!eq(ro, vr.roCarrier)) {
	                        failureReason = "ro.carrier mismatch";
	                        continue;
	                    }
	                }

	                if (!eq(elabel, vr.elabel)) {
	                    failureReason = "e-label mismatch";
	                    continue;
	                }

	                String formula =
	                        "=HYPERLINK(\"" + DPM_LINK_PREFIX + vr.dpm + "\",\"" + vr.dpm + "\")";

	                requests.add(buildUpdateRequest(workbookGid, r, wbDpmCr, formula));
	                matched = true;
	                break;
	            }

	            if (!matched && failureReason != null) {
	                System.out.println(
	                        "Row " + (r + 1) + " NOT updated → " + failureReason
	                );
	            }
	        }

	        // =====================================================
	        // APPLY UPDATES
	        // =====================================================
	        if (!requests.isEmpty()) {
	            try {
	                sheets.spreadsheets().batchUpdate(
	                        workbookSpreadsheetId,
	                        new BatchUpdateSpreadsheetRequest().setRequests(requests)
	                ).execute();
	            } catch (Exception e) {
	                throw new RuntimeException("Failed updating workbook", e);
	            }
	        }

	        System.out.println("Total DPM updates applied: " + requests.size());
	        return workbookTab;
	    }

	    // =====================================================
	    // HELPERS (UNCHANGED LOGIC)
	    // =====================================================
	    private boolean containsEnd(List<CellData> cells) {
	        for (CellData c : cells) {
	            if ("END".equalsIgnoreCase(readValue(c))) return true;
	        }
	        return false;
	    }

	    private boolean eq(String a, String b) {
	        if (a == null || b == null) return false;
	        return normalize(a).equals(normalize(b));
	    }

	    private boolean hasChannel(String v) {
	        return v != null && !v.isBlank() && !v.equals("-");
	    }

	    private String defaultIfEmpty(String v) {
	        return (v == null || v.isBlank()) ? "default" : v;
	    }

	    private String readMerged(List<CellData> cells, int idx, String prev) {
	        String v = readCell(cells, idx);
	        return (v == null || v.isBlank()) ? prev : v;
	    }

	    private String readCell(List<CellData> cells, int idx) {
	        if (cells == null || idx < 0 || cells.size() <= idx) return null;
	        return readValue(cells.get(idx));
	    }

	    private String readValue(CellData c) {
	        return c == null ? null : c.getFormattedValue();
	    }

	    private CellData getCell(List<CellData> cells, int index) {
	        if (cells == null || index < 0 || cells.size() <= index) return null;
	        return cells.get(index);
	    }

	    private Map<String, Integer> mapHeaders(RowData row) {
	        Map<String, Integer> map = new HashMap<>();
	        if (row == null || row.getValues() == null) return map;

	        for (int i = 0; i < row.getValues().size(); i++) {
	            String h = row.getValues().get(i).getFormattedValue();
	            if (h != null) map.put(normalizeHeader(h), i);
	        }
	        return map;
	    }

	    private String normalizeHeader(String h) {
	        return h == null ? null :
	                h.trim().toLowerCase().replaceAll("[^a-z0-9]", "");
	    }

	    private int requireHeader(Map<String, Integer> map, String logicalName, String... aliases) {
	        Integer idx = map.get(normalizeHeader(logicalName));
	        if (idx != null) return idx;

	        for (String a : aliases) {
	            idx = map.get(normalizeHeader(a));
	            if (idx != null) return idx;
	        }
	        throw new IllegalStateException("Column missing: " + logicalName);
	    }

	    private Sheet loadSheetByGid(String spreadsheetId, int gid) {
	        try {
	            Spreadsheet s = sheets.spreadsheets()
	                    .get(spreadsheetId)
	                    .setFields("sheets(properties.sheetId,properties.title,data.rowData.values(formattedValue,note))")
	                    .setIncludeGridData(true)
	                    .execute();

	            return s.getSheets().stream()
	                    .filter(sh -> sh.getProperties().getSheetId() == gid)
	                    .findFirst()
	                    .orElseThrow();
	        } catch (Exception e) {
	            throw new RuntimeException(e);
	        }
	    }

	    private Request buildUpdateRequest(int sheetId, int row, int col, String formula) {
	        CellData cell = new CellData()
	                .setUserEnteredValue(new ExtendedValue().setFormulaValue(formula));

	        return new Request().setUpdateCells(
	                new UpdateCellsRequest()
	                        .setStart(new GridCoordinate()
	                                .setSheetId(sheetId)
	                                .setRowIndex(row)
	                                .setColumnIndex(col))
	                        .setRows(List.of(new RowData().setValues(List.of(cell))))
	                        .setFields("userEnteredValue")
	        );
	    }

	    private String extractSpreadsheetId(String url) {
	        return url.split("/d/")[1].split("/")[0];
	    }

	    private int extractGid(String url) {
	        return Integer.parseInt(url.substring(url.lastIndexOf("gid=") + 4));
	    }

	    private List<String> extractFromValueAndNotes(CellData c) {
	        List<String> list = new ArrayList<>();
	        if (c == null) return list;

	        if (c.getFormattedValue() != null)
	            list.add(c.getFormattedValue().trim());

	        if (c.getNote() != null) {
	            for (String s : c.getNote().split("\\R")) {
	                if (!s.isBlank()) list.add(s.trim());
	            }
	        }
	        return list;
	    }

	    private List<CarrierCountry> splitCarrierCountrySmart(String raw) {
	        List<CarrierCountry> list = new ArrayList<>();
	        if (raw == null || raw.isBlank()) return list;

	        String cleaned = raw
	                .replaceAll("\\s*\\([^)]*\\)", "")   // remove (15 days)
	                .replaceAll("\\bgroup\\b", "")       // remove word "group"
	                .trim();

	        String[] parts = cleaned.split("\\s+", 2);
	        if (parts.length < 2) return list;

	        String carrier = parts[0].trim();
	        String countryPart = parts[1].trim();

	        // Split by comma → Kazakhstan, Azerbaijan
	        for (String c : countryPart.split(",")) {
	            String country = c.trim();
	            if (!country.isEmpty()) {
	                list.add(new CarrierCountry(carrier, country));
	            }
	        }
	        return list;
	    }
	    // =====================================================
	    // MODELS
	    // =====================================================
	    static class ValidationRow {
	        String carrier, country, roCarrier, dpm, elabel;
	        ValidationRow(String c, String co, String ro, String d, String e) {
	            carrier = c;
	            country = co;
	            roCarrier = ro;
	            dpm = d;
	            elabel = e;
	        }
	    }
	    private String normalize(String s) {
	        return s
	                .toLowerCase()
	                .replaceAll("\\s+", " ")   // collapse multiple spaces
	                .replaceAll("\\u00A0", " ") // non-breaking space
	                .trim();
	    }

	    static class CarrierCountry {
	        String carrier, country;
	        CarrierCountry(String c, String co) {
	            carrier = c;
	            country = co;
	        }
	    }

}


