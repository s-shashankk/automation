package com.sasken.automation.devicefetch.service;

import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.model.*;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class DeviceFetchService {

	 private final Sheets sheets;

	    public DeviceFetchService(Sheets sheets) {
	        this.sheets = sheets;
	    }

	    public Map<String, List<String>> fetch(String workbookUrl) {

	        String spreadsheetId = extractSpreadsheetId(workbookUrl);
	        int gid = extractGid(workbookUrl);

	        Sheet sheet = loadSheetByGid(spreadsheetId, gid);
	        List<RowData> rows = sheet.getData().get(0).getRowData();

	        if (rows == null || rows.isEmpty()) {
	            return Map.of();
	        }

	        Map<String, Integer> header = mapHeaders(rows.get(0));

	        int dpmCol = requireHeader(header, "dpm cr");
	        int deviceCol = requireHeader(header, "device id");

	        // ✅ DEDUP USING SET
	        Map<String, Set<String>> temp = new LinkedHashMap<>();

	        for (int r = 1; r < rows.size(); r++) {

	            List<CellData> cells = rows.get(r).getValues();
	            if (cells == null) continue;

	            String dpm = readCell(cells, dpmCol);
	            String device = readCell(cells, deviceCol);

	            if (isBlank(dpm) || isBlank(device)) continue;

	            temp
	                .computeIfAbsent(dpm.trim(), k -> new LinkedHashSet<>())
	                .add(device.trim());
	        }

	        // ✅ Convert Set → List for JSON
	        return temp.entrySet().stream()
	                .collect(Collectors.toMap(
	                        Map.Entry::getKey,
	                        e -> new ArrayList<>(e.getValue()),
	                        (a, b) -> a,
	                        LinkedHashMap::new
	                ));
	    }

	    // ================= HELPERS =================

	    private Sheet loadSheetByGid(String spreadsheetId, int gid) {
	        try {
	            Spreadsheet s = sheets.spreadsheets()
	                    .get(spreadsheetId)
	                    .setFields(
	                        "sheets(properties.sheetId,data.rowData.values(formattedValue))"
	                    )
	                    .setIncludeGridData(true)
	                    .execute();

	            return s.getSheets().stream()
	                    .filter(sh -> sh.getProperties().getSheetId() == gid)
	                    .findFirst()
	                    .orElseThrow(() ->
	                            new RuntimeException("No sheet found for gid=" + gid)
	                    );
	        } catch (Exception e) {
	            throw new RuntimeException("Failed reading sheet", e);
	        }
	    }

	    private Map<String, Integer> mapHeaders(RowData row) {
	        Map<String, Integer> map = new HashMap<>();
	        for (int i = 0; i < row.getValues().size(); i++) {
	            String h = row.getValues().get(i).getFormattedValue();
	            if (h != null) {
	                map.put(normalize(h), i);
	            }
	        }
	        return map;
	    }

	    private int requireHeader(Map<String, Integer> map, String name) {
	        Integer idx = map.get(normalize(name));
	        if (idx == null) {
	            throw new RuntimeException("Missing column: " + name);
	        }
	        return idx;
	    }

	    private String readCell(List<CellData> cells, int idx) {
	        if (cells.size() <= idx) return null;
	        return cells.get(idx).getFormattedValue();
	    }

	    private boolean isBlank(String v) {
	        return v == null || v.isBlank();
	    }

	    private String normalize(String s) {
	        return s.toLowerCase().replaceAll("[^a-z0-9]", "");
	    }

	    private String extractSpreadsheetId(String url) {
	        return url.split("/d/")[1].split("/")[0];
	    }

	    private int extractGid(String url) {
	        return Integer.parseInt(
	                url.substring(url.lastIndexOf("gid=") + 4)
	        );
	    }


}
