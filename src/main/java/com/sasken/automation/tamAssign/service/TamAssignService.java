package com.sasken.automation.tamAssign.service;
import com.sasken.automation.tamAssign.dto.TamSheetRow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;
import java.util.regex.*;

@Service
public class TamAssignService {
	 @Autowired
	    private JiraTamService jiraTamService;

	    @Autowired
	    private com.sasken.automation.jiraautomation.service.ValidationFetchService validationFetchService;

	    // ================= MAIN PROCESS =================

	    public void processTamAssign(
	            String coreId,
	            String password,
	            String workbookUrl,
	            SseEmitter emitter) throws Exception {

	        // 🔥 Read only rows having DPM + TAM
	        List<TamSheetRow> rows =
	                validationFetchService.fetchTamSheet(workbookUrl);

	        for (TamSheetRow row : rows) {

	            String issueKey = row.getIssueKey();
	            String tam = row.getTamCoreId();
	            String preSoak = row.getPreSoak();

	            String comment;

	            if (isSecure(preSoak))
	                comment = buildSecureComment(tam);
	            else
	                comment = buildNonSecureComment(tam, preSoak);

	            try {

	                boolean success =
	                        jiraTamService.safeReviewTransition(
	                                coreId,
	                                password,
	                                issueKey,
	                                tam,
	                                comment
	                        );

	                if(success)
	                    emitter.send("✅ Review Done → " + issueKey);
	                else
	                    emitter.send("⚠ Skipped (Already in Review / Failed) → " + issueKey);

	            }
	            catch(Exception ex) {

	                emitter.send("❌ Skipped (Error) → " + issueKey);
	            }

	            // 🔥🔥🔥 THIS IS THE MOST IMPORTANT LINE
	            // Prevent Jira Rate Limit
	            Thread.sleep(2500);
	        }
	    }

	    // ================= SECURE DETECTION =================

	    private boolean isSecure(String preSoak) {

	        if (preSoak == null) return false;

	        Matcher m =
	                Pattern.compile("\\((.*?)\\)")
	                        .matcher(preSoak);

	        return m.find() &&
	                m.group(1)
	                        .equalsIgnoreCase("S");
	    }

	    // ================= NS REFERENCE DPM =================

	    private String extractReferenceDpm(String preSoak) {

	        if (preSoak == null) return "";

	        Matcher m =
	                Pattern.compile("(DPM-\\d+)")
	                        .matcher(preSoak);

	        return m.find()
	                ? m.group(1)
	                : "";
	    }

	    // ================= SECURE COMMENT =================

	    private String buildSecureComment(String tam) {

	        return "The campaign was sent to the device and upgraded successfully.\n\n" +
	                "The following items were verified:\n\n" +
	                "Homescreen Wallpaper changed - OK\n" +
	                "Shortcuts on the second screen - OK\n\n" +
	                "Contacts\n" +
	                "1 new contacts created with plenty of information - OK\n\n" +
	                "Accounts\n" +
	                "Gmail account associated - OK\n\n" +
	                "Network settings\n" +
	                "Bluetooth on - OK\n\n" +
	                "Applications\n" +
	                "New apps installed - OK\n\n" +
	                "Configurations:\n" +
	                "Ringtone configuration kept - OK\n" +
	                "Alarm configuration kept - OK\n\n" +
	                "Network/Wi-Fi:\n" +
	                "Network tests - OK\n" +
	                "Wi-Fi tests – OK\n\n" +
	                "[~" + tam + "],\n\n" +
	                "When your review/inspection of the *Pre-Soak results* is ready:\n\n" +
	                "It must be approved *{color:red}only{color}* via the {color:red}*Pre-Soak Approval*{color} button.\n" +
	                "Then, set the \"Inspection Complete\" = \"Yes (Approved) or No (Not approved)\"\n" +
	                "*Add* your name to the \"TAM Approvers\" field.";
	    }

	    // ================= NON SECURE COMMENT =================

	    private String buildNonSecureComment(String tam, String preSoak) {

	        String ref = extractReferenceDpm(preSoak);
	        String dpmLink =
	                "[" + ref + "|https://idart.mot.com/browse/" + ref + "]";

	        return
	        "The campaign was sent to the device and upgraded successfully. It was validated through the Pre-Soak reduced scope test\n\n"+

	        "The following items were verified:\n\n"+

	        "About Phone:\n"+
	        "Correct Software version before/after upgrade - OK\n"+
	        "Correct ro.carrier - OK\n"+
	        "SIM status Information - OK\n"+
	        "IMEI - OK\n\n"+

	        "During OTA:\n"+
	        "BOTA Text correctly displayed - OK\n"+
	        "CRN link - OK\n\n"+

	        "Network/Wi-Fi:\n"+
	        "Network tests - OK\n"+
	        "Wi-Fi tests - OK\n\n"+

	        "[~"+tam+"],\n"+
	        "When your review/inspection of the *Pre-Soak results* is ready:\n\n"+

	        "It must be approved {color:red}*only*{color} via the *{color:red}Pre-Soak Approval{color}* button.\n"+
	        "Then, set the \"*Inspection Complete*\" = \"*Yes* (Approved) or *No* (Not approved)\"\n"+
	        "*Add* your name to the \"*TAM Approvers*\" field.\n"+
	        "Update other OPTIONAL fields as desired, like, \"Labels\", \"Carrier TA\" and \"Carrier TA Letter\", if available, etc\n\n"+

	        "The pre-SOAK is using non-secure. However, it is leverage with "
	        +dpmLink+
	        " which has the same MD5 and SKU. Process: http://go.lenovo.com/dpm.secure";
	    }
	
}
