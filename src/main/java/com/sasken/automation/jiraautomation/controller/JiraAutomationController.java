package com.sasken.automation.jiraautomation.controller;


import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import com.sasken.automation.jiraautomation.service.DeviceFetchService;
import com.sasken.automation.jiraautomation.service.JiraDeviceUpdateService;
import com.sasken.automation.jiraautomation.service.ValidationFetchService;

import org.springframework.beans.factory.annotation.Qualifier;
import java.util.*;

@RestController
@RequestMapping("/jira/automation")
public class JiraAutomationController {
	
	@Autowired
	private ValidationFetchService validationFetchService;
	  @Autowired
	    @Qualifier("jiraDeviceFetchService")
	    private DeviceFetchService fetchService;

	    @Autowired
	    private JiraDeviceUpdateService updater;


	    @GetMapping(
	        value = "/update-device",
	        produces = MediaType.TEXT_EVENT_STREAM_VALUE
	    )
	    public SseEmitter updateDevice(
	            @RequestParam String workbookUrl,
	            HttpSession session) {

	        SseEmitter emitter = new SseEmitter(0L);

	        // 🔥 COPY SECURITY CONTEXT
	        SecurityContext context =
	                SecurityContextHolder.getContext();

	        new Thread(() -> {

	            // 🔥 RESTORE CONTEXT INSIDE NEW THREAD
	            SecurityContextHolder.setContext(context);

	            try {

	                String coreId =
	                    (String) session.getAttribute("coreId");

	                String password =
	                    (String) session.getAttribute("password");

	                if(coreId == null || password == null) {
	                    emitter.send("Jira Login Required!");
	                    emitter.complete();
	                    return;
	                }

	                // SHEETS FETCH
	                Map<String,List<String>> grouped =
	                        fetchService.fetch(workbookUrl);

	                // JIRA UPDATE LOOP
	                updater.updateGroupedDeviceIds(
	                        coreId,
	                        password,
	                        grouped,
	                        emitter
	                );

	                emitter.send("All Done ✅");
	                emitter.complete();

	            } catch(Exception e) {

	                try {
	                    emitter.send("❌ " + e.getMessage());
	                } catch(Exception ignored){}

	                emitter.completeWithError(e);
	            }

	        }).start();

	        return emitter;
	    }
	    @GetMapping(
	    		 value="/update-device-sanity",
	    		 produces=MediaType.TEXT_EVENT_STREAM_VALUE
	    		)
	    		public SseEmitter updateDeviceAndSanity(
	    		        @RequestParam String workbookUrl,
	    		        @RequestParam String validationUrl,
	    		        HttpSession session)
	    		{
	    		    SseEmitter emitter = new SseEmitter(0L);

	    		    SecurityContext context =
	    		            SecurityContextHolder.getContext();

	    		    new Thread(() -> {

	    		        SecurityContextHolder.setContext(context);

	    		        try {

	    		            String coreId =
	    		              (String) session.getAttribute("coreId");

	    		            String password =
	    		              (String) session.getAttribute("password");

	    		            if(coreId == null || password == null) {
	    		                emitter.send("Jira Login Required!");
	    		                emitter.complete();
	    		                return;
	    		            }

	    		            Map<String,List<String>> deviceMap =
	    		                    fetchService.fetch(workbookUrl);

	    		            Map<String,List<String>> sanityMap =
	    		                    validationFetchService.fetch(validationUrl);

	    		            updater.updateDeviceAndSanity(
	    		                    coreId,
	    		                    password,
	    		                    deviceMap,
	    		                    sanityMap,
	    		                    emitter
	    		            );

	    		            emitter.send("All Done ✅");
	    		            emitter.complete();

	    		        }
	    		        catch(Exception e){

	    		            try{
	    		                emitter.send("❌ " + e.getMessage());
	    		            }catch(Exception ignored){}

	    		            emitter.completeWithError(e);
	    		        }

	    		    }).start();

	    		    return emitter;
	    		}
	    
	    
}
