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
	            if (h.containsKey("rocarrier")
	                    && h.containsKey("source")
	                    && h.containsKey("softwareta")
	                    && h.containsKey("carrier")
	                    && h.containsKey("dpm")) {
	                headerRowIndex = i;
	                vHeader = h;
	                break;
	            }
	        }

	        if (headerRowIndex == -1) {
	            throw new RuntimeException("Validation header not found ❌");
	        }

	        int vRo      = requireHeader(vHeader, "ro.carrier");
	        int vSource  = requireHeader(vHeader, "source");
	        int vTarget  = requireHeader(vHeader, "software ta");
	        int vCarrier = requireHeader(vHeader, "carrier");
	        int vDpm     = requireHeader(vHeader, "dpm");

	        // -------- Build validation map --------
	        Map<MatchKey, List<ValidationRow>> validationMap = new HashMap<>();

	        String lastRo = null, lastSource = null, lastTarget = null, lastDpm = null;
	        CellData lastCarrierCell = null;

	        for (int r = headerRowIndex + 1; r < vRows.size(); r++) {

	            List<CellData> cells = vRows.get(r).getValues();
	            if (containsEnd(cells)) break;

	            lastRo     = readMerged(cells, vRo, lastRo);
	            lastSource = readMerged(cells, vSource, lastSource);
	            lastTarget = readMerged(cells, vTarget, lastTarget);
	            lastDpm    = readMerged(cells, vDpm, lastDpm);

	            CellData carrierCell = getCell(cells, vCarrier);
	            if (carrierCell != null && carrierCell.getFormattedValue() != null) {
	                lastCarrierCell = carrierCell;
	            }

	            if (lastRo == null || lastSource == null || lastTarget == null
	                    || lastCarrierCell == null || lastDpm == null) {
	                continue;
	            }

	            Set<String> countries = extractCountries(lastCarrierCell);

	            MatchKey key = new MatchKey(
	                    normalize(lastRo),
	                    normalize(lastSource),
	                    normalize(lastTarget)
	            );

	            for (String country : countries) {
	                validationMap
	                        .computeIfAbsent(key, k -> new ArrayList<>())
	                        .add(new ValidationRow(
	                                normalize(country),
	                                lastDpm
	                        ));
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
	            if (h.containsKey("rocarrier")
	                    && h.containsKey("country")
	                    && h.containsKey("otasourceswversion")
	                    && h.containsKey("softwareta")
	                    && h.containsKey("dpmcr")) {
	                wbHeaderRowIndex = i;
	                wHeader = h;
	                break;
	            }
	        }

	        if (wbHeaderRowIndex == -1) {
	            throw new RuntimeException("Workbook header not found ❌");
	        }

	        int wbRo      = requireHeader(wHeader, "ro.carrier");
	        int wbCountry = requireHeader(wHeader, "country");
	        int wbChannel = requireHeader(wHeader, "channel id", "channel id download");
	        int wbSource  = requireHeader(wHeader, "ota source sw version");
	        int wbTarget  = requireHeader(wHeader, "software ta");
	        int wbDpmCr   = requireHeader(wHeader, "dpm cr");

	        List<Request> requests = new ArrayList<>();

	        // =====================================================
	        // MATCH & UPDATE
	        // =====================================================
	        for (int r = wbHeaderRowIndex + 1; r < wRows.size(); r++) {

	            List<CellData> cells = wRows.get(r).getValues();
	            if (containsEnd(cells)) break;

	            String ro      = normalize(readCell(cells, wbRo));
	            String country = normalize(readCell(cells, wbCountry));
	            String source  = normalize(readCell(cells, wbSource));
	            String target  = normalize(readCell(cells, wbTarget));

	            if (ro == null || source == null || target == null || country == null) continue;

	            String channel = normalize(readCell(cells, wbChannel));

	            String primary;
	            if (channel != null && !channel.isBlank() && !channel.equals("-")) {
	                primary = channel;          // 🔑 use Channel ID
	            } else {
	                primary = ro;               // 🔁 fallback to ro.carrier
	            }

	            MatchKey key = new MatchKey(primary, source, target);
	            List<ValidationRow> candidates = validationMap.get(key);

	            if (candidates == null || candidates.isEmpty()) {
	                System.out.println("Row " + (r + 1) + " → no validation match");
	                continue;
	            }

	            ValidationRow selected = null;

	            if (candidates.size() == 1) {
	                selected = candidates.get(0);
	            } else {
	                for (ValidationRow vr : candidates) {
	                    if (country.equals(vr.country)) {
	                        selected = vr;
	                        break;
	                    }
	                }
	            }

	            if (selected == null) {
	                System.out.println("Row " + (r + 1) + " → ambiguous, country mismatch");
	                continue;
	            }

	            String formula =
	                    "=HYPERLINK(\"" + DPM_LINK_PREFIX + selected.dpm + "\",\"" + selected.dpm + "\")";

	            requests.add(buildUpdateRequest(workbookGid, r, wbDpmCr, formula));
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
	    // COUNTRY EXTRACTION (THE REAL FIX)
	    // =====================================================
	    private Set<String> extractCountries(CellData carrierCell) {

	        Set<String> countries = new HashSet<>();

	        // 1️⃣ NOTE has highest priority
	        if (carrierCell.getNote() != null) {
	            for (String line : carrierCell.getNote().split("\\R")) {
	                String c = extractCountryFromText(line);
	                if (c != null) countries.add(c);
	            }
	        }

	        // 2️⃣ Cell value fallback
	        String value = carrierCell.getFormattedValue();
	        if (value != null) {
	            String c = extractCountryFromText(value);
	            if (c != null) countries.add(c);
	        }

	        return countries;
	    }

	    private String extractCountryFromText(String raw) {
	        if (raw == null) return null;

	        // remove (30 days), (15 days), etc.
	        String cleaned = raw.replaceAll("\\s*\\([^)]*\\)", "").trim();

	        // everything AFTER first word is country
	        String[] parts = cleaned.split("\\s+", 2);
	        if (parts.length < 2) return null;

	        return normalize(parts[1]);
	    }

	    // =====================================================
	    // HELPERS
	    // =====================================================
	    private boolean containsEnd(List<CellData> cells) {
	        for (CellData c : cells) {
	            if ("END".equalsIgnoreCase(readValue(c))) return true;
	        }
	        return false;
	    }

	    private String readMerged(List<CellData> cells, int idx, String prev) {
	        String v = readCell(cells, idx);
	        return (v == null || v.isBlank()) ? prev : v;
	    }

	    private String readCell(List<CellData> cells, int idx) {
	        if (cells == null || idx < 0 || cells.size() <= idx) return null;
	        return readValue(cells.get(idx));
	    }

	    private CellData getCell(List<CellData> cells, int idx) {
	        if (cells == null || idx < 0 || cells.size() <= idx) return null;
	        return cells.get(idx);
	    }

	    private String readValue(CellData c) {
	        return c == null ? null : c.getFormattedValue();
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
	        return h.trim().toLowerCase().replaceAll("[^a-z0-9]", "");
	    }

	    private int requireHeader(Map<String, Integer> map, String name, String... aliases) {
	        Integer idx = map.get(normalizeHeader(name));
	        if (idx != null) return idx;
	        for (String a : aliases) {
	            idx = map.get(normalizeHeader(a));
	            if (idx != null) return idx;
	        }
	        throw new IllegalStateException("Column missing: " + name);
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

	    private String normalize(String s) {
	        if (s == null) return null;
	        return s.toLowerCase().replaceAll("\\s+", " ").trim();
	    }

	    // =====================================================
	    // MODELS
	    // =====================================================
	    static class ValidationRow {
	        String country, dpm;
	        ValidationRow(String c, String d) {
	            country = c;
	            dpm = d;
	        }
	    }

	    static class MatchKey {
	        String ro, source, target;
	        MatchKey(String r, String s, String t) {
	            ro = r; source = s; target = t;
	        }
	        public boolean equals(Object o) {
	            if (!(o instanceof MatchKey)) return false;
	            MatchKey k = (MatchKey) o;
	            return ro.equals(k.ro) && source.equals(k.source) && target.equals(k.target);
	        }
	        public int hashCode() {
	            return Objects.hash(ro, source, target);
	        }
	    }

}


