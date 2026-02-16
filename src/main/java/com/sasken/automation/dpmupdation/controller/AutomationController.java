package com.sasken.automation.dpmupdation.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import com.sasken.automation.dpmupdation.service.AutomationService;
@RestController
@CrossOrigin // allow frontend calls
public class AutomationController {
	  private final AutomationService automationService;

	    public AutomationController(AutomationService automationService) {
	        this.automationService = automationService;
	    }

	    @PostMapping("/update")
	    public ResponseEntity<String> update(
	            @RequestParam String validationSheetUrl,
	            @RequestParam String workbookSheetUrl
	    ) {
	        try {
	            // ✅ Service now returns the tab name being updated
	            String tabName =
	                    automationService.writeHello(validationSheetUrl, workbookSheetUrl);

	            return ResponseEntity.ok(
	                    "✅ Update completed successfully\n" +
	                    "Updated tab: " + tabName
	            );

	        }catch (Exception e) {
	            return ResponseEntity
	                    .badRequest()
	                    .body("❌ Error:\n" + e.getMessage());
	        }
	    }

	    @GetMapping("/health")
	    public String health() {
	        return "OK";
	    }
}