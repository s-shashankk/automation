package com.sasken.automation.jiraautomation.service;


import java.util.*;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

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
import com.google.api.services.sheets.v4.model.*;

@Service
public class ValidationFetchService {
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

	            // 🔥 DYNAMIC HEADER FINDING
	            int headerRowIndex = -1;
	            Map<String,Integer> header = null;

	            for(int i=0;i<Math.min(15,rows.size());i++){

	                Map<String,Integer> tempHeader =
	                    mapHeaders(rows.get(i));

	                if(tempHeader.containsKey(normalize("dpm")) &&
	                   tempHeader.containsKey(normalize("cm validation")))
	                {
	                    headerRowIndex = i;
	                    header = tempHeader;
	                    break;
	                }
	            }

	            if(headerRowIndex == -1){
	                throw new RuntimeException(
	                    "Could not find DPM / CM Validation header row"
	                );
	            }

	            int dpmCol =
	                requireHeader(header,"dpm");

	            int sanityCol =
	                requireHeader(header,"cm validation");

	            Map<String,Set<String>> temp =
	                new LinkedHashMap<>();

	            String lastSeenSanity = null;

	            // 🔥 START AFTER HEADER ROW
	            for(int r=headerRowIndex+1;
	                    r<rows.size();
	                    r++){

	                List<CellData> cells =
	                    rows.get(r).getValues();

	                if(cells==null) continue;

	                String sanity =
	                    readCell(cells,sanityCol);

	                if(!isBlank(sanity)){
	                    lastSeenSanity = sanity.trim();
	                }

	                String dpm =
	                    readCell(cells,dpmCol);

	                if(isBlank(dpm) ||
	                   isBlank(lastSeenSanity))
	                   continue;

	                temp
	                .computeIfAbsent(
	                    dpm.trim(),
	                    k->new LinkedHashSet<>()
	                )
	                .add(lastSeenSanity);
	            }

	            return temp.entrySet().stream()
	                .collect(Collectors.toMap(
	                    Map.Entry::getKey,
	                    e->new ArrayList<>(e.getValue()),
	                    (a,b)->a,
	                    LinkedHashMap::new
	                ));

	        }
	        catch(Exception e){
	            throw new RuntimeException(
	                "Validation sheet read failed",e);
	        }
	    }

	    // ===== HELPERS =====

	    private Sheet loadSheetByGid(
	        Sheets sheets,
	        String spreadsheetId,
	        int gid){

	        try{

	            Spreadsheet s =
	                sheets.spreadsheets()
	                .get(spreadsheetId)
	                .setFields(
	                "sheets(properties.sheetId,data.rowData.values(formattedValue))"
	                )
	                .setIncludeGridData(true)
	                .execute();

	            return s.getSheets().stream()
	                .filter(sh->
	                sh.getProperties().getSheetId()==gid)
	                .findFirst()
	                .orElseThrow();
	        }
	        catch(Exception e){
	            throw new RuntimeException(e);
	        }
	    }

	    private Map<String,Integer> mapHeaders(
	        RowData row){

	        Map<String,Integer> map=
	            new HashMap<>();

	        if(row.getValues()==null)
	            return map;

	        for(int i=0;
	            i<row.getValues().size();i++){

	            String h =
	                row.getValues()
	                .get(i)
	                .getFormattedValue();

	            if(h!=null){
	                map.put(normalize(h),i);
	            }
	        }
	        return map;
	    }

	    private int requireHeader(
	        Map<String,Integer> map,
	        String name){

	        Integer idx =
	            map.get(normalize(name));

	        if(idx==null)
	        throw new RuntimeException(
	            "Missing column: "+name);

	        return idx;
	    }

	    private String readCell(
	        List<CellData> cells,
	        int idx){

	        if(cells.size()<=idx)
	        return null;

	        return cells.get(idx)
	               .getFormattedValue();
	    }

	    private boolean isBlank(String v){
	        return v==null||v.isBlank();
	    }

	    private String normalize(String s){
	        return s.toLowerCase()
	        .replaceAll("[^a-z0-9]","");
	    }

	    private String extractSpreadsheetId(
	        String url){
	        return url.split("/d/")[1]
	                  .split("/")[0];
	    }

	    private int extractGid(
	        String url){
	        return Integer.parseInt(
	        url.substring(
	        url.lastIndexOf("gid=")+4));
	    }
	    
	    // TAM Assign help method
	    
	    public List<com.sasken.automation.tamAssign.dto.TamSheetRow>
	    fetchTamSheet(String workbookUrl)
	    {
	        try {

	            String spreadsheetId = extractSpreadsheetId(workbookUrl);
	            int gid = extractGid(workbookUrl);

	            Sheets sheets = buildSheetsClient();

	            Sheet sheet = loadSheetByGid(sheets, spreadsheetId, gid);
	            List<RowData> rows = sheet.getData().get(0).getRowData();

	            if (rows == null || rows.isEmpty())
	                return List.of();

	            int headerRowIndex = -1;
	            Map<String,Integer> header = null;

	            for(int i=0;i<Math.min(15,rows.size());i++){

	                Map<String,Integer> tempHeader = mapHeaders(rows.get(i));

	                if(tempHeader.containsKey(normalize("dpm")) &&
	                   tempHeader.containsKey(normalize("tam")) &&
	                   tempHeader.containsKey(normalize("presoak")))
	                {
	                    headerRowIndex = i;
	                    header = tempHeader;
	                    break;
	                }
	            }

	            if(headerRowIndex == -1){
	                throw new RuntimeException(
	                    "DPM / TAM / PreSoak column not found"
	                );
	            }

	            int dpmCol = requireHeader(header,"dpm");
	            int tamCol = requireHeader(header,"tam");
	            int preSoakCol = requireHeader(header,"presoak");

	            List<com.sasken.automation.tamAssign.dto.TamSheetRow> list =
	                    new ArrayList<>();

	            for(int r=headerRowIndex+1; r<rows.size(); r++){

	                List<CellData> cells = rows.get(r).getValues();
	                if(cells==null) continue;

	                String dpm = readCell(cells,dpmCol);
	                String tam = readCell(cells,tamCol);
	                String preSoak = readCell(cells,preSoakCol);

	                // ONLY rows having TAM
	                if(isBlank(dpm) || isBlank(tam))
	                    continue;

	                com.sasken.automation.tamAssign.dto.TamSheetRow row =
	                        new com.sasken.automation.tamAssign.dto.TamSheetRow();

	                row.setIssueKey(dpm.trim());
	                row.setTamCoreId(tam.trim());
	                row.setPreSoak(preSoak);

	                list.add(row);
	            }

	            return list;

	        } catch(Exception e){
	            throw new RuntimeException(
	                "TAM Sheet read failed",e);
	        }
	    }
}
