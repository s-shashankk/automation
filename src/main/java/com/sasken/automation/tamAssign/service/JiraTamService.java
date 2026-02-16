package com.sasken.automation.tamAssign.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
public class JiraTamService {

	private RestTemplate restTemplate = new RestTemplate();

    private static final String BASE_URL = "https://idart.mot.com";

    // 🔥 YOUR REVIEW TRANSITION
   private static final String REVIEW_TRANSITION_ID = "41";

    // 🔥 Resolution = Approve
    private static final String APPROVE_RESOLUTION_ID = "11206";

    // 🔥 Fields from your workflow screen
    private static final String TAM_APPROVER_FIELD = "customfield_16779";
    private static final String PRESOAK_RESULT_FIELD = "customfield_26029";
    private static final String PRESOAK_ATTACHED_FIELD = "customfield_26030";

    // 🔥 PreSoak Values
    private static final String PRESOAK_PASSED = "59080";
    private static final String PRESOAK_ATTACHED_YES = "59082";

    
    private void ensureOwnership(
            String coreId,
            String password,
            String issueKey) {

        try {

            String getUrl = BASE_URL +
                    "/rest/api/2/issue/" +
                    issueKey +
                    "?fields=assignee";

            HttpHeaders headers = new HttpHeaders();
            headers.setBasicAuth(coreId, password);

            HttpEntity<Void> entity =
                    new HttpEntity<>(headers);

            ResponseEntity<JsonNode> response =
                    restTemplate.exchange(
                            getUrl,
                            HttpMethod.GET,
                            entity,
                            JsonNode.class
                    );

            String currentAssignee =
                    response.getBody()
                            .path("fields")
                            .path("assignee")
                            .path("name")
                            .asText("");

            // 🔥 If not owned by automation user
            if (!coreId.equalsIgnoreCase(currentAssignee)) {

                String assignUrl = BASE_URL +
                        "/rest/api/2/issue/" +
                        issueKey +
                        "/assignee";

                Map<String,Object> body =
                        Map.of("name", coreId);

                HttpHeaders assignHeaders =
                        new HttpHeaders();
                assignHeaders.setContentType(
                        MediaType.APPLICATION_JSON);
                assignHeaders.setBasicAuth(
                        coreId, password);

               HttpEntity<Map<String,Object>>
                        assignEntity =
                        new HttpEntity<>(
                                body, assignHeaders);

                restTemplate.exchange(
                        assignUrl,
                        HttpMethod.PUT,
                        assignEntity,
                        String.class
                );

                Thread.sleep(800); //Let JIRA sync
           }

        } catch(Exception ignored){}
    }
    
    public boolean safeReviewTransition(
            String coreId,
            String password,
            String issueKey,
            String tamCoreId,
            String comment) {

        // 🔥 STEP 1: Skip if already in REVIEW
        if(isAlreadyInReview(coreId, password, issueKey))
            return false;

        int maxRetry = 3;

        for(int attempt = 1; attempt <= maxRetry; attempt++) {

            try {

                // 🔥 STEP 2: Take ownership ONLY when needed
                ensureOwnership(coreId, password, issueKey);

                reviewTransition(
                        coreId,
                        password,
                        issueKey,
                        tamCoreId,
                        comment
                );

                return true;
            }

            catch(Exception e) {

                String msg = e.getMessage();

                if(msg != null &&
                   msg.contains("Cannot perform transition"))
                    return false;

                if(msg != null &&
                  (msg.contains("Time limit exceeded")
                   || msg.contains("429"))) {

                    try {
                        Thread.sleep(2500);
                    } catch(Exception ignored){}

                    continue;
                }

                return false;
            }
        }

        return false;
    }
    
    

    public void reviewTransition(
            String coreId,
            String password,
            String issueKey,
            String tamCoreId,
            String comment) {
    	
        String url = BASE_URL +
                "/rest/api/2/issue/" +
                issueKey +
                "/transitions";

        // ================= TRANSITION =================

        Map<String,Object> transition =
                Map.of("id", REVIEW_TRANSITION_ID);

        // ================= ASSIGNEE =================

        Map<String,Object> assignee =
                Map.of("name", tamCoreId);

        // ================= TAM APPROVER =================

        Map<String,Object> tamUser =
                Map.of("name", tamCoreId);

        // ================= FIELDS =================

        Map<String,Object> fields = new HashMap<>();

        fields.put(
                "resolution",
                Map.of("id", APPROVE_RESOLUTION_ID)
        );

        fields.put(
                "assignee",
                Map.of("name", tamCoreId)
        );

        fields.put(
                TAM_APPROVER_FIELD,
                List.of(
                   Map.of("name", tamCoreId)
                )
        );

        fields.put(
                PRESOAK_RESULT_FIELD,
                Map.of("id", PRESOAK_PASSED)
        );

        fields.put(
                PRESOAK_ATTACHED_FIELD,
                Map.of("id", PRESOAK_ATTACHED_YES)
        );

        // ================= COMMENT =================

        Map<String,Object> commentAdd =
                Map.of(
                        "add",
                        Map.of("body", comment)
                );

        Map<String,Object> update =
                Map.of(
                        "comment",
                        List.of(commentAdd)
                );

        // ================= BODY =================

        Map<String,Object> body = new HashMap<>();
        body.put("transition", transition);
        body.put("fields", fields);
        body.put("update", update);

        // ================= HEADERS =================

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBasicAuth(coreId, password);

        HttpEntity<Map<String,Object>> entity =
                new HttpEntity<>(body, headers);

        // ================= CALL =================

        restTemplate.exchange(
                url,
                HttpMethod.POST,
                entity,
                String.class
        );
       
   }
    
    public boolean isAlreadyInReview(
            String coreId,
            String password,
            String issueKey) {

        try {

            String url = BASE_URL +
                    "/rest/api/2/issue/" +
                    issueKey +
                    "?fields=status";

            HttpHeaders headers = new HttpHeaders();
            headers.setBasicAuth(coreId, password);

            HttpEntity<Void> entity =
                    new HttpEntity<>(headers);

            ResponseEntity<JsonNode> response =
                    restTemplate.exchange(
                            url,
                            HttpMethod.GET,
                            entity,
                            JsonNode.class
                    );

            String status =
                    response.getBody()
                            .path("fields")
                            .path("status")
                            .path("name")
                            .asText("");

            return status.equalsIgnoreCase("Review");

        } catch(Exception e){
            return false;
        }
    }
    

}