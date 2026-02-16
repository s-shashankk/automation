package com.sasken.automation.jiraautomation.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.model.CellData;
import com.google.api.services.sheets.v4.model.RowData;
import com.google.api.services.sheets.v4.model.Sheet;
import com.google.api.services.sheets.v4.model.Spreadsheet;
@Service("jiraDeviceFetchService")
public class DeviceFetchService {
	@Autowired
	private OAuth2AuthorizedClientService clientService;
	
	private Sheets buildSheetsClient() throws Exception {

	    OAuth2AuthenticationToken auth =
	        (OAuth2AuthenticationToken)
	        SecurityContextHolder.getContext().getAuthentication();

	    OAuth2AuthorizedClient client =
	        clientService.loadAuthorizedClient(
	            auth.getAuthorizedClientRegistrationId(),
	            auth.getName()
	        );

	    String accessToken =
	        client.getAccessToken().getTokenValue();

	    GoogleCredentials credentials =
	        GoogleCredentials.create(
	            new AccessToken(accessToken, null)
	        );

	    return new Sheets.Builder(
	        GoogleNetHttpTransport.newTrustedTransport(),
	        GsonFactory.getDefaultInstance(),
	        new HttpCredentialsAdapter(credentials)
	    )
	    .setApplicationName("Automation")
	    .build();
	}
	
	
	   public Map<String, List<String>> fetch(String workbookUrl) {

    try {

        String spreadsheetId = extractSpreadsheetId(workbookUrl);
        int gid = extractGid(workbookUrl);

        Sheets sheets = buildSheetsClient();

        Sheet sheet = loadSheetByGid(sheets, spreadsheetId, gid);
        List<RowData> rows = sheet.getData().get(0).getRowData();

        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }

        Map<String, Integer> header = mapHeaders(rows.get(0));

        int dpmCol = requireHeader(header, "dpm cr");
        int deviceCol = requireHeader(header, "device id");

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

        return temp.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> new ArrayList<>(e.getValue()),
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

    } catch(Exception e) {

        throw new RuntimeException("Failed reading sheet", e);
    }
}

	    // ================= HELPERS =================

	    private Sheet loadSheetByGid(Sheets sheets, String spreadsheetId, int gid) {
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
