package com.sasken.automation.jiraautomation.service;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

@Service
public class JiraService {
	 private static final String BASE_URL =
	            "https://idart.mot.com";

	    private WebClient getClient() {
	        return WebClient.builder()
	                .baseUrl(BASE_URL)
	                .build();
	    }

	    public void updateDeviceOnly(String coreId,
                             String password,
                             String issueKey,
                             String deviceId) {

    WebClient client = getClient();

    // STEP 1 : GET TRANSITIONS
    Map transitions = client.get()
            .uri("/rest/api/2/issue/{issueKey}/transitions", issueKey)
            .headers(h -> h.setBasicAuth(coreId, password))
            .retrieve()
            .bodyToMono(Map.class)
            .block();

    List<Map> transitionList =
            (List<Map>) transitions.get("transitions");

    String transitionId = null;

    for (Map t : transitionList) {

        String name = (String) t.get("name");

        if ("CR Updates".equalsIgnoreCase(name)
         || "Update Issue".equalsIgnoreCase(name)) {

            transitionId = (String) t.get("id");
            break;
        }
    }

    if (transitionId == null)
        throw new RuntimeException("Transition not found");

    // STEP 2 : TRANSITION + DEVICE UPDATE
    client.post()
            .uri("/rest/api/2/issue/{issueKey}/transitions", issueKey)
            .headers(h -> h.setBasicAuth(coreId, password))
            .bodyValue(Map.of(
                    "transition",
                    Map.of("id", transitionId),
                    "fields",
                    Map.of(
                       "customfield_26166", deviceId
                    )
            ))
            .retrieve()
            .toBodilessEntity()
            .block();
}
	    
	    public void updateBoth(String coreId,
                String password,
                String issueKey,
                String deviceIds,
                String sanityUrls)
{
WebClient client = getClient();

// STEP 1: GET TRANSITIONS
Map transitions = client.get()
     .uri("/rest/api/2/issue/{issueKey}/transitions", issueKey)
     .headers(h -> h.setBasicAuth(coreId, password))
     .retrieve()
     .bodyToMono(Map.class)
     .block();

List<Map> transitionList =
     (List<Map>) transitions.get("transitions");

String transitionId = null;

for (Map t : transitionList) {

 String name = (String) t.get("name");

 if ("CR Updates".equalsIgnoreCase(name)
  || "Update Issue".equalsIgnoreCase(name)) {

     transitionId = (String) t.get("id");
     break;
 }
}

if (transitionId == null)
 throw new RuntimeException("Transition not found");

// STEP 2: UPDATE BOTH FIELDS
client.post()
 .uri("/rest/api/2/issue/{issueKey}/transitions", issueKey)
 .headers(h -> h.setBasicAuth(coreId,password))
 .bodyValue(Map.of(
     "transition", Map.of("id", transitionId),
     "fields", Map.of(
         "customfield_26166", deviceIds,
         "customfield_25963", sanityUrls
     )
 ))
 .retrieve()
 .toBodilessEntity()
 .block();
}

}
